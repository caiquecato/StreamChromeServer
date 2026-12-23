"""Direct HTTPS/Debrid library downloader into Movies and Series folders."""
from concurrent.futures import ThreadPoolExecutor
import http.client
from pathlib import Path
import queue
import re
import secrets
import socket
import ssl
import threading
import time
import urllib.error
from urllib.parse import unquote, urlparse
import urllib.request

from stremio_imdb import get_addon_stream, urlopen_resilient

VIDEO_EXTENSIONS = {'.mp4', '.mkv', '.avi', '.mov', '.m4v', '.webm', '.ts', '.m2ts', '.mpg', '.mpeg', '.wmv'}
_INVALID_WIN_CHARS = re.compile(r'[<>:"/\\|?*\x00-\x1f]')
_RESERVED_WIN_NAMES = {'CON', 'PRN', 'AUX', 'NUL', *(f'COM{i}' for i in range(1, 10)), *(f'LPT{i}' for i in range(1, 10))}
_SEASON_EP_RE = re.compile(r'(?:S\d{1,2}E\d{1,3}|\b\d{1,2}x\d{1,3}\b)', re.I)
CHUNK_BYTES = 256 * 1024
DISK_BUFFER_BYTES = 4 * 1024 * 1024
QUEUE_CHUNKS = 48
PARALLEL_BLOCK_BYTES = 16 * 1024 * 1024
PARALLEL_MIN_BYTES = 8 * 1024 * 1024
PARALLEL_WORKERS = 3
PARALLEL_MAX_BUFFER_BLOCKS = 12
MAX_STALL_RETRIES = 15
MAX_INITIAL_CONNECT_RETRIES = 3
DOWNLOAD_USER_AGENT = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36'


def _retry_after_seconds(headers, default_delay):
    raw = str((headers.get('Retry-After') if headers else '') or '').strip()
    if raw:
        try:
            return max(2.0, min(60.0, float(raw)))
        except ValueError:
            pass
    return max(2.0, min(60.0, float(default_delay)))


def _format_network_error(err):
    """Map socket/urllib errors to a clean user-facing message without leaking URLs."""
    reason = getattr(err, 'reason', None)
    text = f'{err} {reason or ""}'.strip()
    low = text.lower()
    if 'timed out' in low or isinstance(err, TimeoutError) or isinstance(reason, TimeoutError):
        return 'Source server timed out. Try another source.'
    if any(tok in low for tok in ('refused', 'getaddrinfo', 'unreachable', 'name resolution', 'nodename nor servname')):
        return 'Source server is unreachable. Try another source.'
    if 'http://' in low or 'https://' in low:
        return 'Connection interrupted.'
    return str(err)[:160] or 'Connection interrupted.'


def _safe_win_name(text, fallback='Video', max_len=110):
    cleaned = _INVALID_WIN_CHARS.sub(' ', str(text or ''))
    cleaned = re.sub(r'\s+', ' ', cleaned).strip().rstrip('. ')
    if not cleaned or cleaned in ('.', '..') or cleaned.upper() in _RESERVED_WIN_NAMES:
        return fallback
    return cleaned[:max_len].rstrip('. ') or fallback


def _parse_total_from_headers(headers, status, appended_offset):
    cr = headers.get('Content-Range', '')
    if status == 206 and '/' in cr:
        tail = cr.rsplit('/', 1)[1].strip()
        if tail.isdigit():
            return int(tail)
    cl = headers.get('Content-Length', '')
    if str(cl).isdigit():
        return int(cl) + (appended_offset if status == 206 else 0)
    return 0


def _open_media_stream(req, timeout=30):
    try:
        return urlopen_resilient(req, timeout=timeout)
    except urllib.error.URLError as err:
        # Some Debrid CDN storage nodes serve expired chain timestamps; keep CA + hostname checks strict.
        if isinstance(err.reason, ssl.SSLCertVerificationError) and getattr(err.reason, 'verify_code', None) == 10:
            ctx = ssl.create_default_context()
            ctx.verify_flags |= getattr(ssl, 'X509_V_FLAG_NO_CHECK_TIME', 0x200000)
            return urllib.request.urlopen(req, timeout=timeout, context=ctx)
        raise


_DEFAULT_OPEN_MEDIA_STREAM = _open_media_stream


class LibraryDownloadService:
    """Downloads direct HTTPS/Debrid streams straight into the Movies or Series library folder."""

    def __init__(self, server_root, on_complete=None, max_workers=2):
        self.server_root = Path(server_root).resolve()
        self.on_complete = on_complete
        self._executor = ThreadPoolExecutor(max_workers=max_workers)
        self._lock = threading.RLock()
        self._jobs = {}
        self._closing = False

    def _build_target_path(self, kind, title, year, season, episode, episode_title, filename, url):
        raw_name = Path(str(filename or '')).name or Path(unquote(urlparse(url).path)).name or 'Video.mkv'
        ext = Path(raw_name).suffix.lower()
        if ext not in VIDEO_EXTENSIONS:
            url_ext = Path(unquote(urlparse(url).path)).suffix.lower()
            ext = url_ext if url_ext in VIDEO_EXTENSIONS else '.mkv'

        raw_stem = Path(raw_name).stem
        safe_title = _safe_win_name(title, fallback='Untitled', max_len=90)
        year_match = re.search(r'(19|20)\d{2}', str(year or ''))
        year_str = year_match.group(0) if year_match else ''

        if kind in ('series', 'episode'):
            s_num = max(1, int(season or 1))
            e_num = max(1, int(episode or 1))
            series_folder = f'{safe_title} ({year_str})' if year_str else safe_title
            folder = self.server_root / 'Series' / _safe_win_name(series_folder, fallback=safe_title, max_len=100) / f'Season {s_num:02d}'
            if _SEASON_EP_RE.search(raw_stem):
                stem = _safe_win_name(raw_stem, fallback=f'{safe_title} - S{s_num:02d}E{e_num:02d}', max_len=130)
            else:
                ep_tail = _safe_win_name(episode_title or raw_stem, fallback='', max_len=60)
                base_stem = f'{safe_title} - S{s_num:02d}E{e_num:02d}'
                stem = f'{base_stem} - {ep_tail}' if ep_tail else base_stem
            subtitle = f'S{s_num:02d}E{e_num:02d}'
        else:
            folder_name = f'{safe_title} ({year_str})' if year_str else safe_title
            folder = self.server_root / 'Movies' / _safe_win_name(folder_name, fallback=safe_title, max_len=100)
            stem = _safe_win_name(raw_stem, fallback=folder_name, max_len=130)
            subtitle = year_str or 'Movie'

        target = (folder / f'{stem}{ext}').resolve()
        if not target.is_relative_to(self.server_root):
            raise ValueError('Invalid download destination path.')
        return target, subtitle

    def _serialize(self, job, catalog_lookup=None):
        item_id = ''
        if job['state'] == 'complete' and callable(catalog_lookup):
            try:
                item_id = catalog_lookup(job['rel_path']) or ''
            except Exception:
                item_id = ''
        return {
            'id': job['id'],
            'kind': job['kind'],
            'title': job['title'],
            'subtitle': job['subtitle'],
            'imdb_id': job['imdb_id'],
            'season': job['season'],
            'episode': job['episode'],
            'filename': job['filename'],
            'rel_path': job['rel_path'],
            'state': job['state'],
            'downloaded': job['downloaded'],
            'total': job['total'],
            'speed': job['speed'],
            'eta': job['eta'],
            'error': job['error'],
            'catalog_item_id': item_id,
            'stream_token': job['stream_token'],
        }

    def enqueue_from_token(self, data):
        with self._lock:
            if self._closing:
                raise ValueError('The download service is shutting down.')
        stream_token = str(data.get('stream_token') or '').strip()
        stream = get_addon_stream(stream_token)
        url = str(stream.get('url') or '').strip()
        if not urlparse(url).scheme in ('http', 'https'):
            raise ValueError('Only HTTP/HTTPS streams can be downloaded directly.')

        kind = str(data.get('kind') or stream.get('kind') or 'movie').strip().lower()
        if kind not in ('movie', 'series', 'episode'):
            kind = 'movie'
        title = str(data.get('title') or stream.get('name') or 'Video').strip()
        year = str(data.get('year') or '')
        season = data.get('season') if data.get('season') is not None else stream.get('season')
        episode = data.get('episode') if data.get('episode') is not None else stream.get('episode')
        episode_title = str(data.get('episode_title') or '')
        filename = str(data.get('filename') or stream.get('filename') or '')
        imdb_id = str(data.get('imdb_id') or stream.get('imdb_id') or '').strip()

        target_path, subtitle = self._build_target_path(kind, title, year, season, episode, episode_title, filename, url)
        rel_path = target_path.relative_to(self.server_root).as_posix()

        with self._lock:
            if self._closing:
                raise ValueError('The download service is shutting down.')
            for existing in self._jobs.values():
                if existing['target_path'] == target_path and existing['state'] in ('queued', 'downloading'):
                    return self._serialize(existing)
            job_id = secrets.token_urlsafe(12)
            job = {
                'id': job_id,
                'stream_token': stream_token,
                'kind': 'series' if kind in ('series', 'episode') else 'movie',
                'title': title[:140],
                'subtitle': subtitle,
                'imdb_id': imdb_id,
                'season': int(season) if season is not None and str(season).isdigit() else None,
                'episode': int(episode) if episode is not None and str(episode).isdigit() else None,
                'filename': target_path.name,
                'rel_path': rel_path,
                'target_path': target_path,
                'url': url,
                'headers': dict(stream.get('headers') or {}),
                'state': 'queued',
                'downloaded': 0,
                'total': int(stream.get('video_size') or 0),
                'speed': 0,
                'eta': None,
                'error': '',
                'created_at': time.time(),
                'cancel_event': threading.Event(),
            }
            self._jobs[job_id] = job
            self._executor.submit(self._run_job, job)
            return self._serialize(job)

    def _probe_range_support(self, job, cancel_ev):
        if job['total'] > 0 and job['total'] < PARALLEL_MIN_BYTES:
            return False, job['total'], ''
        req = urllib.request.Request(
            job['url'],
            headers={'User-Agent': DOWNLOAD_USER_AGENT, **job['headers'], 'Range': 'bytes=0-0'},
        )
        try:
            with _open_media_stream(req, timeout=10) as resp:
                status = getattr(resp, 'status', 200)
                final_url = resp.geturl() if hasattr(resp, 'geturl') else job['url']
                if final_url:
                    job['resolved_url'] = final_url
                total = _parse_total_from_headers(resp.headers, status, 0) or job['total']
                return (status == 206 and total >= PARALLEL_MIN_BYTES), total, ''
        except (urllib.error.URLError, http.client.HTTPException, TimeoutError, ssl.SSLError, OSError) as err:
            return False, job['total'], _format_network_error(err)

    def _run_parallel_range_job(self, job, part, resume_from, total, cancel_ev):
        remaining = total - resume_from
        num_blocks = (remaining + PARALLEL_BLOCK_BYTES - 1) // PARALLEL_BLOCK_BYTES
        if num_blocks <= 1:
            return False

        with self._lock:
            job['downloaded'] = resume_from
            job['total'] = total

        state_lock = threading.Lock()
        cond = threading.Condition(state_lock)
        next_fetch_idx = 0
        next_write_idx = 0
        ready_blocks = {}
        worker_errors = []
        rate_limit_until = [0.0]
        downloaded_live = resume_from
        win_start = time.monotonic()
        win_bytes = 0

        def _register_socket(sock):
            if sock is None:
                return
            with self._lock:
                job.setdefault('active_sockets', set()).add(sock)
                stopping = cancel_ev.is_set()
            if stopping:
                try:
                    sock.shutdown(socket.SHUT_RDWR)
                except OSError:
                    pass

        def _unregister_socket(sock):
            if sock is None:
                return
            with self._lock:
                socks = job.get('active_sockets')
                if socks:
                    socks.discard(sock)

        def _close_conn(wconn):
            conn = wconn[2]
            if conn is not None:
                try:
                    conn.close()
                except OSError:
                    pass
                wconn[0] = None
                wconn[1] = None
                wconn[2] = None

        def _fetch_block_keepalive(target_url, req_headers, start, end, expected, wconn):
            parsed = urlparse(target_url)
            path = parsed.path or '/'
            if parsed.query:
                path = f'{path}?{parsed.query}'
            if wconn[2] is None or wconn[0] != parsed.scheme or wconn[1] != parsed.netloc:
                _close_conn(wconn)
                if parsed.scheme == 'https':
                    ctx = ssl.create_default_context()
                    try:
                        conn = http.client.HTTPSConnection(parsed.netloc, timeout=8, context=ctx)
                        conn.connect()
                    except ssl.SSLCertVerificationError as err:
                        if getattr(err, 'verify_code', None) == 10:
                            ctx.verify_flags |= getattr(ssl, 'X509_V_FLAG_NO_CHECK_TIME', 0x200000)
                            conn = http.client.HTTPSConnection(parsed.netloc, timeout=8, context=ctx)
                            conn.connect()
                        else:
                            raise
                else:
                    conn = http.client.HTTPConnection(parsed.netloc, timeout=8)
                    conn.connect()
                wconn[0], wconn[1], wconn[2] = parsed.scheme, parsed.netloc, conn
            conn = wconn[2]
            _register_socket(conn.sock)
            try:
                conn.request('GET', path, headers={**req_headers, 'Connection': 'keep-alive'})
                resp = conn.getresponse()
                if resp.status in (301, 302, 303, 307, 308):
                    resp.read()
                    _close_conn(wconn)
                    return None, resp.status
                if resp.status != 206:
                    resp.read()
                    _close_conn(wconn)
                    raise urllib.error.HTTPError(target_url, resp.status, resp.reason, resp.headers, None)
                buf = bytearray()
                while len(buf) < expected and not cancel_ev.is_set():
                    chunk = resp.read(min(CHUNK_BYTES, expected - len(buf)))
                    if not chunk:
                        break
                    buf.extend(chunk)
                if str(resp.getheader('Connection') or '').lower() == 'close' or len(buf) != expected:
                    _close_conn(wconn)
                return bytes(buf), 206
            finally:
                _unregister_socket(conn.sock)

        def _fetch_block(idx, wconn):
            start = resume_from + idx * PARALLEL_BLOCK_BYTES
            end = min(total - 1, start + PARALLEL_BLOCK_BYTES - 1)
            expected = end - start + 1
            for attempt in range(8):
                if cancel_ev.is_set():
                    return None
                wait_rl = rate_limit_until[0] - time.monotonic()
                if wait_rl > 0 and cancel_ev.wait(wait_rl):
                    return None
                buf = bytearray()
                sock = None
                req_headers = {'User-Agent': DOWNLOAD_USER_AGENT, **job['headers'], 'Range': f'bytes={start}-{end}'}
                target_url = job.get('resolved_url') or job['url']
                try:
                    if _open_media_stream is _DEFAULT_OPEN_MEDIA_STREAM:
                        data, status = _fetch_block_keepalive(target_url, req_headers, start, end, expected, wconn)
                        if status in (301, 302, 303, 307, 308):
                            job['resolved_url'] = ''
                            target_url = job['url']
                        elif data is not None and len(data) == expected:
                            return data
                        else:
                            continue
                    req = urllib.request.Request(target_url, headers=req_headers)
                    with _open_media_stream(req, timeout=10) as resp:
                        if getattr(resp, 'status', 200) != 206:
                            raise ValueError(f'Expected HTTP 206, got {getattr(resp, "status", 200)}')
                        final_url = resp.geturl() if hasattr(resp, 'geturl') else target_url
                        if final_url:
                            job['resolved_url'] = final_url
                        sock = getattr(getattr(getattr(resp, 'fp', None), 'raw', None), '_sock', None)
                        _register_socket(sock)
                        while len(buf) < expected and not cancel_ev.is_set():
                            chunk = resp.read(min(CHUNK_BYTES, expected - len(buf)))
                            if not chunk:
                                break
                            buf.extend(chunk)
                    if cancel_ev.is_set():
                        return None
                    if len(buf) == expected:
                        return bytes(buf)
                except urllib.error.HTTPError as err:
                    _close_conn(wconn)
                    if err.code in (401, 403, 404, 410) and job.get('resolved_url') and job['resolved_url'] != job['url']:
                        job['resolved_url'] = ''
                        continue
                    if err.code == 429 and attempt < 7:
                        delay = _retry_after_seconds(err.headers, min(30.0, 3.0 * (attempt + 1)))
                        rate_limit_until[0] = max(rate_limit_until[0], time.monotonic() + delay)
                        if cancel_ev.wait(delay):
                            return None
                        continue
                    if err.code not in (429, 500, 502, 503, 504) or attempt == 7:
                        raise
                except (urllib.error.URLError, http.client.HTTPException, TimeoutError, ssl.SSLError, OSError, ValueError):
                    _close_conn(wconn)
                    if attempt == 7:
                        raise
                finally:
                    _unregister_socket(sock)
                if cancel_ev.wait(min(6.0, 0.5 + attempt * 0.7)):
                    return None
            raise ValueError(f'Block {idx} failed after retries.')

        def _worker():
            nonlocal next_fetch_idx, downloaded_live, win_start, win_bytes
            wconn = [None, None, None]
            try:
                while not cancel_ev.is_set():
                    with cond:
                        while (
                            not cancel_ev.is_set()
                            and not worker_errors
                            and next_fetch_idx < num_blocks
                            and (next_fetch_idx - next_write_idx) >= PARALLEL_MAX_BUFFER_BLOCKS
                        ):
                            cond.wait(timeout=0.3)
                        if cancel_ev.is_set() or worker_errors or next_fetch_idx >= num_blocks:
                            return
                        idx = next_fetch_idx
                        next_fetch_idx += 1
                    data = _fetch_block(idx, wconn)
                    if data is None:
                        return
                    with cond:
                        ready_blocks[idx] = data
                        downloaded_live += len(data)
                        win_bytes += len(data)
                        now = time.monotonic()
                        elapsed = now - win_start
                        if elapsed >= 0.4:
                            speed = int(win_bytes / elapsed)
                            win_start = now
                            win_bytes = 0
                        else:
                            speed = int(win_bytes / max(0.05, elapsed))
                        eta = int((total - downloaded_live) / speed) if (total > downloaded_live and speed > 0) else None
                        with self._lock:
                            job['downloaded'] = min(total, downloaded_live)
                            job['speed'] = speed
                            job['eta'] = eta
                        cond.notify_all()
            except Exception as exc:
                with cond:
                    worker_errors.append(exc)
                    cond.notify_all()
            finally:
                _close_conn(wconn)

        threads = [threading.Thread(target=_worker, daemon=True) for _ in range(min(PARALLEL_WORKERS, num_blocks))]
        for th in threads:
            th.start()

        try:
            with part.open('ab' if resume_from > 0 else 'wb', buffering=DISK_BUFFER_BYTES) as out:
                while next_write_idx < num_blocks and not cancel_ev.is_set():
                    with cond:
                        while next_write_idx not in ready_blocks and not worker_errors and not cancel_ev.is_set():
                            cond.wait(timeout=0.3)
                        if cancel_ev.is_set():
                            break
                        if worker_errors and next_write_idx not in ready_blocks:
                            raise worker_errors[0]
                        data = ready_blocks.pop(next_write_idx)
                        next_write_idx += 1
                        cond.notify_all()
                    out.write(data)
        finally:
            with cond:
                cond.notify_all()
            for th in threads:
                th.join(timeout=5)
        if worker_errors and not cancel_ev.is_set():
            raise worker_errors[0]
        return True

    def _run_job(self, job):
        target = job['target_path']
        part = target.with_name(target.name + '.part')
        cancel_ev = job['cancel_event']
        if cancel_ev.is_set():
            with self._lock:
                job['state'] = 'cancelled'
            return

        try:
            target.parent.mkdir(parents=True, exist_ok=True)
            with self._lock:
                job['state'] = 'downloading'
                job['error'] = ''

            resume_initial = part.stat().st_size if part.is_file() else 0
            if job['total'] > 0 and resume_initial >= job['total']:
                part.replace(target)
                final_size = target.stat().st_size
                with self._lock:
                    job.update(state='complete', downloaded=final_size, total=max(job['total'], final_size), speed=0, eta=0)
                if callable(self.on_complete):
                    self.on_complete(dict(job))
                return

            range_ok, probed_total, probe_err = self._probe_range_support(job, cancel_ev)
            if range_ok and probed_total >= PARALLEL_MIN_BYTES and not cancel_ev.is_set():
                if self._run_parallel_range_job(job, part, resume_initial, probed_total, cancel_ev):
                    if cancel_ev.is_set():
                        paused = bool(job.get('pause_requested'))
                        try:
                            if not paused and not job.get('preserve_partial') and part.exists():
                                part.unlink()
                        except OSError:
                            pass
                        with self._lock:
                            job.update(state='paused' if paused else 'cancelled', speed=0, eta=None)
                        return
                    part.replace(target)
                    final_size = target.stat().st_size
                    with self._lock:
                        job.update(state='complete', downloaded=final_size, total=max(job['total'], final_size), speed=0, eta=0)
                    if callable(self.on_complete):
                        self.on_complete(dict(job))
                    return

            stalls = 1 if (resume_initial == 0 and probe_err) else 0
            last_error = probe_err if stalls else ''
            if stalls > 0:
                with self._lock:
                    job['error'] = f'Retrying ({stalls}/{MAX_INITIAL_CONNECT_RETRIES}): {last_error}'
            while not cancel_ev.is_set():
                resume_from = part.stat().st_size if part.is_file() else 0
                if job['total'] > 0 and resume_from >= job['total']:
                    break

                req_headers = {'User-Agent': DOWNLOAD_USER_AGENT, **job['headers']}
                if resume_from > 0:
                    req_headers['Range'] = f'bytes={resume_from}-'
                req = urllib.request.Request(job['url'], headers=req_headers)

                progressed_bytes = 0
                connect_timeout = 10 if resume_from == 0 else 15
                try:
                    with _open_media_stream(req, timeout=connect_timeout) as resp:
                        # Interrupt the socket, not BufferedReader.close(), which waits on its read lock.
                        active_socket = getattr(getattr(getattr(resp, 'fp', None), 'raw', None), '_sock', None)
                        with self._lock:
                            job['active_socket'] = active_socket
                            stopping = cancel_ev.is_set()
                        if stopping and active_socket is not None:
                            try:
                                active_socket.shutdown(socket.SHUT_RDWR)
                            except OSError:
                                pass
                        status = getattr(resp, 'status', 200)
                        append_mode = status == 206 and resume_from > 0
                        downloaded = resume_from if append_mode else 0
                        total = _parse_total_from_headers(resp.headers, status, downloaded) or job['total']
                        with self._lock:
                            job['downloaded'] = downloaded
                            job['total'] = total

                        win_start = time.monotonic()
                        win_bytes = 0
                        write_q = queue.Queue(maxsize=QUEUE_CHUNKS)
                        write_err = []

                        def _disk_writer():
                            try:
                                with part.open('ab' if append_mode else 'wb', buffering=DISK_BUFFER_BYTES) as out:
                                    while True:
                                        item = write_q.get()
                                        if item is None:
                                            break
                                        out.write(item)
                            except OSError as exc:
                                write_err.append(exc)

                        writer = threading.Thread(target=_disk_writer, daemon=True)
                        writer.start()
                        try:
                            while not cancel_ev.is_set():
                                if write_err:
                                    raise write_err[0]
                                chunk = resp.read(CHUNK_BYTES)
                                if not chunk:
                                    break
                                while not cancel_ev.is_set():
                                    if write_err:
                                        raise write_err[0]
                                    try:
                                        write_q.put(chunk, timeout=0.5)
                                        break
                                    except queue.Full:
                                        continue
                                n = len(chunk)
                                progressed_bytes += n
                                win_bytes += n
                                downloaded += n
                                now = time.monotonic()
                                elapsed = now - win_start
                                if elapsed >= 0.35:
                                    speed = int(win_bytes / elapsed)
                                    win_start = now
                                    win_bytes = 0
                                else:
                                    speed = int(win_bytes / max(0.05, elapsed))
                                eta = int((total - downloaded) / speed) if (total > downloaded and speed > 0) else None
                                with self._lock:
                                    job['downloaded'] = downloaded
                                    if total > 0:
                                        job['total'] = total
                                    job['speed'] = speed
                                    job['eta'] = eta
                                    if job['error']:
                                        job['error'] = ''
                        finally:
                            while True:
                                try:
                                    write_q.put(None, timeout=0.2)
                                    break
                                except queue.Full:
                                    try:
                                        write_q.get_nowait()
                                    except queue.Empty:
                                        pass
                            writer.join(timeout=15)
                        if write_err:
                            raise write_err[0]

                        if cancel_ev.is_set():
                            break
                        if total <= 0 or downloaded >= total:
                            break
                        last_error = f'Connection closed at {downloaded}/{total} bytes.'
                except urllib.error.HTTPError as err:
                    if err.code in (416, 429, 500, 502, 503, 504) and not cancel_ev.is_set():
                        last_error = f'HTTP {err.code}'
                        if err.code == 429:
                            delay = _retry_after_seconds(err.headers, min(30.0, 3.0 * (stalls + 1)))
                            if cancel_ev.wait(delay):
                                break
                    else:
                        raise
                except (urllib.error.URLError, http.client.HTTPException, TimeoutError, ssl.SSLError, OSError) as err:
                    if cancel_ev.is_set():
                        break
                    last_error = _format_network_error(err)
                finally:
                    with self._lock:
                        job.pop('active_socket', None)

                if progressed_bytes >= CHUNK_BYTES:
                    stalls = 0
                else:
                    stalls += 1
                max_retries = MAX_INITIAL_CONNECT_RETRIES if (resume_from == 0 and progressed_bytes == 0) else MAX_STALL_RETRIES
                if stalls >= max_retries:
                    raise ValueError(last_error or 'Download stalled after repeated retries.')
                with self._lock:
                    job.update(
                        speed=0,
                        eta=None,
                        error=f'Retrying ({stalls}/{max_retries}): {last_error}' if last_error else '',
                    )
                if cancel_ev.wait(min(5.0, 0.5 + stalls * 0.5)):
                    break

            if cancel_ev.is_set():
                paused = bool(job.get('pause_requested'))
                try:
                    if not paused and not job.get('preserve_partial') and part.exists():
                        part.unlink()
                except OSError:
                    pass
                with self._lock:
                    job.update(state='paused' if paused else 'cancelled', speed=0, eta=None)
                return

            part.replace(target)
            final_size = target.stat().st_size
            with self._lock:
                job.update(state='complete', downloaded=final_size, total=max(job['total'], final_size), speed=0, eta=0)
            if callable(self.on_complete):
                self.on_complete(dict(job))
        except urllib.error.HTTPError as err:
            with self._lock:
                if cancel_ev.is_set():
                    next_state = 'paused' if job.get('pause_requested') else 'cancelled'
                else:
                    next_state = 'failed'
                job.update(state=next_state, speed=0, eta=None, error='' if cancel_ev.is_set() else f'HTTP {err.code}')
        except (urllib.error.URLError, http.client.HTTPException, TimeoutError, ssl.SSLError, OSError, ValueError) as err:
            if cancel_ev.is_set():
                paused = bool(job.get('pause_requested'))
                try:
                    if not paused and not job.get('preserve_partial') and part.exists():
                        part.unlink()
                except OSError:
                    pass
                with self._lock:
                    job.update(state='paused' if paused else 'cancelled', speed=0, eta=None)
            else:
                with self._lock:
                    job.update(state='failed', speed=0, eta=None, error=str(err)[:160] or 'Download failed.')
        finally:
            with self._lock:
                job.pop('active_socket', None)

    def shutdown(self):
        """Stop downloads without waiting on network reads; keep resumable partial files."""
        with self._lock:
            if self._closing:
                return
            self._closing = True
            sockets = []
            for job in self._jobs.values():
                if job['state'] in ('queued', 'downloading'):
                    job['preserve_partial'] = not job['cancel_event'].is_set()
                    job['cancel_event'].set()
                    if job['state'] == 'queued':
                        job['state'] = 'cancelled'
                    if job.get('active_socket') is not None:
                        sockets.append(job['active_socket'])
                    for s in job.get('active_sockets') or ():
                        sockets.append(s)
        self._executor.shutdown(wait=False, cancel_futures=True)
        for connection in sockets:
            try:
                connection.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass

    def list_jobs(self, catalog_lookup=None):
        with self._lock:
            ordered = sorted(self._jobs.values(), key=lambda j: j['created_at'], reverse=True)
            return [self._serialize(j, catalog_lookup=catalog_lookup) for j in ordered]

    def cancel(self, job_id):
        target_id = str(job_id or '').strip()
        with self._lock:
            job = self._jobs.get(target_id)
            if not job:
                raise ValueError('Download job not found.')
            if job['state'] in ('queued', 'downloading', 'paused'):
                job['pause_requested'] = False
                job['preserve_partial'] = False
                job['cancel_event'].set()
                if job['state'] in ('queued', 'paused'):
                    part = job['target_path'].with_name(job['target_path'].name + '.part')
                    try:
                        if part.exists():
                            part.unlink()
                    except OSError:
                        pass
                    job.update(state='cancelled', speed=0, eta=None)
            return self._serialize(job)

    def pause(self, job_id):
        target_id = str(job_id or '').strip()
        sockets = []
        with self._lock:
            job = self._jobs.get(target_id)
            if not job:
                raise ValueError('Download job not found.')
            if job['state'] in ('queued', 'downloading'):
                job['pause_requested'] = True
                job['preserve_partial'] = True
                job['cancel_event'].set()
                job.update(state='paused', speed=0, eta=None)
                if job.get('active_socket') is not None:
                    sockets.append(job['active_socket'])
                for s in job.get('active_sockets') or ():
                    sockets.append(s)
            res = self._serialize(job)
        for sock in sockets:
            try:
                sock.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass
        return res

    def resume(self, job_id):
        target_id = str(job_id or '').strip()
        with self._lock:
            if self._closing:
                raise ValueError('Download service is shutting down.')
            job = self._jobs.get(target_id)
            if not job:
                raise ValueError('Download job not found.')
            if job['state'] not in ('paused', 'failed'):
                return self._serialize(job)
            job['cancel_event'] = threading.Event()
            job['pause_requested'] = False
            job['preserve_partial'] = False
            job['error'] = ''
            job.update(state='queued', speed=0, eta=None)
            self._executor.submit(self._run_job, job)
            return self._serialize(job)

    def clear_finished(self):
        with self._lock:
            self._jobs = {k: v for k, v in self._jobs.items() if v['state'] in ('queued', 'downloading', 'paused')}
            return []
