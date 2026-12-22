"""Real segmented fMP4 HLS transcoding/remuxing session manager."""
from pathlib import Path
import re
import secrets
import shutil
import subprocess
import tempfile
import threading
import time

SESSION_ID_RE = re.compile(r'^[A-Za-z0-9_-]{8,32}$')
SEGMENT_FILE_RE = re.compile(r'^(?:index\.m3u8|init\.mp4|seg_\d{5}\.m4s)$')
SESSION_TTL_SECONDS = 120
STARTUP_TIMEOUT_SECONDS = 12.0


def build_input_and_codec_args(ffmpeg_bin, source, metadata, seek, audio='', compatibility=False, max_height=0, use_nvenc=False):
    """Build shared FFmpeg input, track mapping, and video/audio codec arguments."""
    cmd = [ffmpeg_bin, '-nostdin', '-hide_banner', '-loglevel', 'error', '-fflags', '+genpts+discardcorrupt', '-ss', str(seek)]
    if str(source).startswith(('http://', 'https://')):
        cmd += ['-reconnect', '1', '-reconnect_streamed', '1', '-reconnect_delay_max', '5']
    if metadata.get('headers'):
        cmd += ['-headers', metadata['headers']]
    cmd += ['-i', source]
    if metadata.get('audio_url'):
        cmd += ['-ss', str(seek)]
        if metadata.get('audio_headers'):
            cmd += ['-headers', metadata['audio_headers']]
        cmd += ['-i', metadata['audio_url']]
    cmd += ['-map', '0:v:0']
    if audio:
        if not str(audio).isdigit() or int(audio) not in [item['index'] for item in metadata['audio_tracks']]:
            raise ValueError('Invalid audio track.')
        cmd += ['-map', '1:a:0' if metadata.get('audio_url') else '0:' + str(audio)]
    else:
        cmd += ['-map', '1:a:0' if metadata.get('audio_url') else '0:a:0?']

    force_transcode = bool(compatibility) or int(max_height or 0) > 0
    if metadata['video_codec'] in ('h264', 'hevc', 'av1') and not force_transcode:
        # Preserve the same pre-roll for audio and copied video after input seeking.
        for index in reversed([i for i, value in enumerate(cmd) if value == '-ss']):
            cmd.insert(index, '-noaccurate_seek')
        cmd += ['-c:v', 'copy']
        if metadata['video_codec'] == 'hevc':
            cmd += ['-tag:v', 'hvc1']
    else:
        if int(max_height or 0) > 0:
            cmd += ['-vf', f"scale=-2:'min(ih,{int(max_height)})'"]
        if use_nvenc:
            cmd += ['-c:v', 'h264_nvenc', '-preset', 'p4', '-cq', '23', '-pix_fmt', 'yuv420p']
        else:
            cmd += ['-c:v', 'libx264', '-preset', 'veryfast', '-crf', '21', '-pix_fmt', 'yuv420p']

    cmd += ['-c:a', 'aac', '-b:a', '192k', '-ac', '2', '-sn', '-dn', '-map_chapters', '-1', '-avoid_negative_ts', 'make_zero', '-max_muxing_queue_size', '2048']
    return cmd


def build_hls_command(ffmpeg_bin, source, metadata, seek, output_dir, audio='', compatibility=False, max_height=0, use_nvenc=False):
    """Build an FFmpeg command producing fragmented MP4 HLS playlists and segments."""
    out = Path(output_dir)
    cmd = build_input_and_codec_args(
        ffmpeg_bin, source, metadata, seek,
        audio=audio, compatibility=compatibility, max_height=max_height, use_nvenc=use_nvenc,
    )
    cmd += [
        '-f', 'hls',
        '-hls_time', '4',
        '-hls_playlist_type', 'event',
        '-hls_segment_type', 'fmp4',
        '-hls_fmp4_init_filename', 'init.mp4',
        '-hls_flags', 'independent_segments+temp_file',
        '-hls_segment_filename', str(out / 'seg_%05d.m4s'),
        str(out / 'index.m3u8'),
    ]
    return cmd


class HlsSessionManager:
    """Manages active per-client FFmpeg HLS processes and temporary segment folders."""

    def __init__(self, ffmpeg_bin, attach_process=None, creationflags=0, root_dir=None, session_ttl=SESSION_TTL_SECONDS):
        self.ffmpeg_bin = str(ffmpeg_bin)
        self.attach_process = attach_process
        self.creationflags = creationflags
        self.session_ttl = session_ttl
        self._owns_root = root_dir is None
        self.root = Path(root_dir) if root_dir is not None else Path(tempfile.mkdtemp(prefix='streamchrome-hls-'))
        self.root.mkdir(parents=True, exist_ok=True)
        self._lock = threading.RLock()
        self._sessions = {}
        self._stop_event = threading.Event()
        self._reaper = threading.Thread(target=self._reap_loop, daemon=True)
        self._reaper.start()

    def _reap_loop(self):
        while not self._stop_event.wait(15.0):
            with self._lock:
                self._prune_expired_locked(time.monotonic())

    def _terminate_entry(self, entry):
        proc = entry.get('process')
        if proc is not None and proc.poll() is None:
            try:
                proc.terminate()
                proc.wait(timeout=2.5)
            except (OSError, subprocess.TimeoutExpired):
                try:
                    proc.kill()
                    proc.wait(timeout=1.5)
                except (OSError, subprocess.TimeoutExpired):
                    pass
        shutil.rmtree(entry['dir'], ignore_errors=True)

    def _prune_expired_locked(self, now):
        expired = [sid for sid, entry in self._sessions.items() if now - entry['last_access'] > self.session_ttl]
        for sid in expired:
            self._terminate_entry(self._sessions.pop(sid))

    def start_session(self, client_key, source, metadata, seek, audio='', compatibility=False, max_height=0, use_nvenc=False, startup_timeout=STARTUP_TIMEOUT_SECONDS):
        now = time.monotonic()
        with self._lock:
            self._prune_expired_locked(now)
            previous_ids = [sid for sid, entry in self._sessions.items() if entry['client_key'] == str(client_key)]
            for sid in previous_ids:
                self._terminate_entry(self._sessions.pop(sid))

            session_id = secrets.token_urlsafe(12)
            session_dir = (self.root / session_id).resolve()
            session_dir.mkdir(parents=True, exist_ok=True)
            log_path = session_dir / 'ffmpeg.log'
            cmd = build_hls_command(
                self.ffmpeg_bin, source, metadata, seek, session_dir,
                audio=audio, compatibility=compatibility, max_height=max_height, use_nvenc=use_nvenc,
            )
            try:
                with log_path.open('wb') as err_file:
                    process = subprocess.Popen(
                        cmd,
                        cwd=str(session_dir),
                        stdin=subprocess.DEVNULL,
                        stdout=subprocess.DEVNULL,
                        stderr=err_file,
                        creationflags=self.creationflags,
                    )
            except FileNotFoundError:
                shutil.rmtree(session_dir, ignore_errors=True)
                raise ValueError('FFmpeg not found. Install FFmpeg to play videos.') from None
            if self.attach_process is not None:
                self.attach_process(process)

            entry = {
                'id': session_id,
                'client_key': str(client_key),
                'dir': session_dir,
                'process': process,
                'last_access': now,
            }
            self._sessions[session_id] = entry

        playlist_path = session_dir / 'index.m3u8'
        init_path = session_dir / 'init.mp4'
        deadline = time.monotonic() + float(startup_timeout)
        while time.monotonic() < deadline:
            exited = process.poll() is not None
            if playlist_path.is_file() and init_path.is_file():
                try:
                    content = playlist_path.read_text(encoding='utf-8', errors='ignore')
                    if '.m4s' in content:
                        return {
                            'session_id': session_id,
                            'playlist_url': f'/api/hls/{session_id}/index.m3u8',
                        }
                except OSError:
                    pass
            if exited:
                break
            time.sleep(0.1)

        err_detail = ''
        try:
            err_detail = log_path.read_text(encoding='utf-8', errors='ignore').strip()
        except OSError:
            pass
        self.stop_session(session_id)
        if process.poll() is not None:
            raise ValueError(err_detail.splitlines()[-1] if err_detail else 'FFmpeg could not prepare HLS playback. Try H.264 compatibility or VLC.')
        raise ValueError('Timed out waiting for the first HLS video segment.')

    def read_file(self, session_id, filename):
        if not SESSION_ID_RE.fullmatch(str(session_id or '')) or not SEGMENT_FILE_RE.fullmatch(str(filename or '')):
            return None
        with self._lock:
            self._prune_expired_locked(time.monotonic())
            entry = self._sessions.get(session_id)
            if entry is None:
                return None
            entry['last_access'] = time.monotonic()
            session_dir = entry['dir'].resolve()

        target = (session_dir / filename).resolve()
        if not target.is_relative_to(session_dir) or not target.is_file():
            return None
        try:
            data = target.read_bytes()
        except OSError:
            return None
        if filename == 'index.m3u8':
            return data, 'application/vnd.apple.mpegurl; charset=utf-8', 'no-store'
        if filename == 'init.mp4':
            return data, 'video/mp4', 'public, max-age=3600'
        return data, 'video/iso.segment', 'public, max-age=3600'

    def stop_session(self, session_id):
        if not session_id:
            return {'stopped': False}
        with self._lock:
            entry = self._sessions.pop(str(session_id), None)
        if entry is None:
            return {'stopped': False}
        self._terminate_entry(entry)
        return {'stopped': True}

    def shutdown(self):
        self._stop_event.set()
        with self._lock:
            entries = list(self._sessions.values())
            self._sessions.clear()
        for entry in entries:
            self._terminate_entry(entry)
        if self._owns_root:
            shutil.rmtree(self.root, ignore_errors=True)
