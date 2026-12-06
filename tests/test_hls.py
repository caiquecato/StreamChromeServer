from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

PROJECT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(PROJECT / 'src'))

from hls_service import HlsSessionManager, build_hls_command


def _find_ffmpeg():
    candidates = [
        PROJECT / 'scratch' / 'engines' / 'ffmpeg' / 'ffmpeg.exe',
        PROJECT / 'dist' / 'local-1.0.0' / 'portable' / 'app' / 'ffmpeg' / 'ffmpeg.exe',
        Path(r'D:\StreamChromeServer\app\ffmpeg\ffmpeg-9.0.2-essentials_build\bin\ffmpeg.exe'),
    ]
    for path in candidates:
        if path.is_file():
            return str(path)
    return shutil.which('ffmpeg')


class HlsServiceTests(unittest.TestCase):
    def test_build_hls_command_copy_hevc_and_compat_transcode(self):
        meta = {
            'video_codec': 'hevc',
            'audio_tracks': [{'index': 1, 'label': 'English'}],
        }
        cmd = build_hls_command('ffmpeg', 'movie.mkv', meta, 42.5, 'C:/tmp/hls-out', audio='1')
        self.assertIn('-noaccurate_seek', cmd)
        self.assertLess(cmd.index('-noaccurate_seek'), cmd.index('-ss'))
        self.assertIn('-c:v', cmd)
        self.assertEqual(cmd[cmd.index('-c:v') + 1], 'copy')
        self.assertEqual(cmd[cmd.index('-tag:v') + 1], 'hvc1')
        self.assertEqual(cmd[cmd.index('-f') + 1], 'hls')
        self.assertEqual(cmd[cmd.index('-hls_segment_type') + 1], 'fmp4')
        self.assertEqual(cmd[cmd.index('-hls_fmp4_init_filename') + 1], 'init.mp4')
        self.assertEqual(cmd[cmd.index('-hls_flags') + 1], 'independent_segments+temp_file')
        self.assertTrue(cmd[-1].endswith('index.m3u8'))

        compat_cmd = build_hls_command('ffmpeg', 'movie.mkv', meta, 42.5, 'C:/tmp/hls-out', compatibility=True)
        self.assertNotIn('-noaccurate_seek', compat_cmd)
        self.assertNotIn('-tag:v', compat_cmd)
        self.assertEqual(compat_cmd[compat_cmd.index('-c:v') + 1], 'libx264')

    def test_read_file_rejects_path_traversal_and_invalid_names(self):
        with tempfile.TemporaryDirectory() as td:
            mgr = HlsSessionManager('ffmpeg', root_dir=Path(td) / 'hls')
            self.assertIsNone(mgr.read_file('../escape', 'index.m3u8'))
            self.assertIsNone(mgr.read_file('validSession1', 'ffmpeg.log'))
            self.assertIsNone(mgr.read_file('validSession1', '../init.mp4'))
            self.assertIsNone(mgr.read_file('validSession1', 'seg_00001.ts'))
            self.assertIsNone(mgr.read_file('validSession1', 'index.m3u8'))
            mgr.shutdown()

    def test_live_ffmpeg_generates_fmp4_segments_and_cleans_up(self):
        ffmpeg = _find_ffmpeg()
        if not ffmpeg:
            self.skipTest('FFmpeg executable not found for live HLS integration test.')
        with tempfile.TemporaryDirectory() as td:
            td_path = Path(td)
            sample = td_path / 'sample.mkv'
            subprocess.run(
                [
                    ffmpeg, '-y', '-loglevel', 'error',
                    '-f', 'lavfi', '-i', 'testsrc2=duration=5:size=320x180:rate=24',
                    '-f', 'lavfi', '-i', 'sine=frequency=440:duration=5',
                    '-c:v', 'libx264', '-preset', 'ultrafast', '-g', '24',
                    '-c:a', 'aac', str(sample),
                ],
                check=True,
                timeout=30,
            )
            hls_root = td_path / 'hls_sessions'
            mgr = HlsSessionManager(ffmpeg, root_dir=hls_root)
            try:
                info = mgr.start_session(
                    '127.0.0.1',
                    str(sample),
                    {'video_codec': 'h264', 'audio_tracks': [{'index': 1, 'label': 'Audio'}]},
                    0.0,
                )
                sid = info['session_id']
                self.assertEqual(info['playlist_url'], f'/api/hls/{sid}/index.m3u8')
                m3u8 = mgr.read_file(sid, 'index.m3u8')
                self.assertIsNotNone(m3u8)
                self.assertIn('#EXTM3U', m3u8[0].decode('utf-8'))
                self.assertIn('.m4s', m3u8[0].decode('utf-8'))

                init_mp4 = mgr.read_file(sid, 'init.mp4')
                self.assertIsNotNone(init_mp4)
                self.assertGreater(len(init_mp4[0]), 64)
                self.assertEqual(init_mp4[1], 'video/mp4')

                seg0 = mgr.read_file(sid, 'seg_00000.m4s')
                self.assertIsNotNone(seg0)
                self.assertGreater(len(seg0[0]), 64)
                self.assertEqual(seg0[1], 'video/iso.segment')

                self.assertTrue(mgr.stop_session(sid)['stopped'])
                self.assertIsNone(mgr.read_file(sid, 'index.m3u8'))
            finally:
                mgr.shutdown()


if __name__ == '__main__':
    unittest.main()
