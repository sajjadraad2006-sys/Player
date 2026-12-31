import json
import os
import sys
import unittest
from unittest.mock import MagicMock, patch

# Add app/src/main/python to sys.path
PYTHON_SRC_DIR = os.path.abspath(
    os.path.join(os.path.dirname(__file__), "..", "..", "main", "python")
)
if PYTHON_SRC_DIR not in sys.path:
    sys.path.insert(0, PYTHON_SRC_DIR)

import lrr_extractor  # noqa: E402


class FakeDownloadError(Exception):
    pass


class TestLrrExtractorFormatFallback(unittest.TestCase):
    def setUp(self):
        self._orig_yt_dlp = lrr_extractor.yt_dlp
        self._orig_available = lrr_extractor.YT_DLP_AVAILABLE

    def tearDown(self):
        lrr_extractor.yt_dlp = self._orig_yt_dlp
        lrr_extractor.YT_DLP_AVAILABLE = self._orig_available

    def _make_request(self, url="https://www.youtube.com/watch?v=test123", intent="DOWNLOAD"):
        return json.dumps({
            "requestId": "req-test-1",
            "sourceUrl": url,
            "intent": intent,
        })

    def test_multi_client_fallback_recovers_from_format_unavailable(self):
        """When android_vr fails with 'Requested format is not available', ios/tv/web_safari/default fallback succeeds."""
        seen_clients = []
        seen_formats = []
        seen_ignore_no_formats = []

        class MockYoutubeDL:
            def __init__(self, opts):
                self.opts = opts
                client = (
                    opts.get("extractor_args", {})
                    .get("youtube", {})
                    .get("player_client", ["default"])
                )
                seen_clients.append(tuple(client))
                seen_formats.append(opts.get("format"))
                seen_ignore_no_formats.append(opts.get("ignore_no_formats_error"))

            def __enter__(self):
                return self

            def __exit__(self, exc_type, exc, tb):
                return False

            def extract_info(self, url, download=False):
                client = (
                    self.opts.get("extractor_args", {})
                    .get("youtube", {})
                    .get("player_client", ["default"])
                )
                if client == ["visionos"]:
                    raise FakeDownloadError("ERROR: [youtube] test123: Requested format is not available.")
                return {
                    "id": "test123",
                    "extractor_key": "Youtube",
                    "webpage_url": url,
                    "title": "The 2011 Jupiter Incident (Christmas Kids parody by @secretasian6)",
                    "uploader": "secretasian6",
                    "duration": 185,
                    "formats": [
                        {
                            "format_id": "18",
                            "url": "https://rr1---sn.example.invalid/videoplayback?itag=18&expire=1890000000",
                            "ext": "mp4",
                            "acodec": "mp4a.40.2",
                            "vcodec": "avc1.42001E",
                            "tbr": 350,
                            "protocol": "https",
                        }
                    ],
                }

            @staticmethod
            def sanitize_info(info):
                return info

        mock_yt_dlp = MagicMock()
        mock_yt_dlp.YoutubeDL = MockYoutubeDL
        lrr_extractor.yt_dlp = mock_yt_dlp
        lrr_extractor.YT_DLP_AVAILABLE = True

        with patch.object(lrr_extractor, "_is_safe_url_for_extraction", return_value=(True, None)), \
             patch.object(lrr_extractor, "_probe_candidate_playable", return_value=True):
            raw = lrr_extractor.resolve_source(self._make_request())

        resp = json.loads(raw)
        self.assertTrue(resp["success"], f"Expected success after fallback, got: {resp}")
        self.assertEqual(resp["lease"]["formatId"], "18")
        self.assertEqual(resp["lease"]["mediaKind"], "MUXED_AUDIO_VIDEO")
        self.assertGreaterEqual(len(seen_clients), 2)
        self.assertEqual(seen_clients[0], ("visionos",))
        self.assertIn("bestaudio[ext=m4a]", seen_formats[0])
        self.assertTrue(seen_ignore_no_formats[0])

    def test_all_clients_exhausted_returns_actionable_format_unavailable(self):
        """Only after all fallback clients fail should FormatUnavailable be returned."""
        seen_clients = []

        class MockYoutubeDL:
            def __init__(self, opts):
                client = (
                    opts.get("extractor_args", {})
                    .get("youtube", {})
                    .get("player_client", ["default"])
                )
                seen_clients.append(tuple(client))

            def __enter__(self):
                return self

            def __exit__(self, exc_type, exc, tb):
                return False

            def extract_info(self, url, download=False):
                raise FakeDownloadError("ERROR: Requested format is not available")

            @staticmethod
            def sanitize_info(info):
                return info

        mock_yt_dlp = MagicMock()
        mock_yt_dlp.YoutubeDL = MockYoutubeDL
        lrr_extractor.yt_dlp = mock_yt_dlp
        lrr_extractor.YT_DLP_AVAILABLE = True

        with patch.object(lrr_extractor, "_is_safe_url_for_extraction", return_value=(True, None)):
            raw = lrr_extractor.resolve_source(self._make_request())

        resp = json.loads(raw)
        self.assertFalse(resp["success"])
        self.assertEqual(resp["error"]["technicalCode"], "FormatUnavailable")
        # Must have tried multiple clients before giving up
        self.assertGreaterEqual(len(seen_clients), 5)
        self.assertIn(("visionos",), seen_clients)
        self.assertIn(("android_vr",), seen_clients)
        self.assertIn(("ios",), seen_clients)
        self.assertIn(("tv",), seen_clients)
        self.assertIn(("web_safari",), seen_clients)
        self.assertIn(("default",), seen_clients)

    def test_extract_best_lease_prefers_direct_over_segmented_and_falls_back_to_hls_muxed(self):
        """_extract_best_lease prefers DIRECT_RESOURCE audio, then DIRECT muxed, then HLS/DASH audio/muxed."""
        # 1. Only segmented HLS audio + segmented muxed + video_only direct -> must pick HLS audio, never video_only
        formats_hls_only = [
            {
                "format_id": "137",
                "url": "https://example.com/video_only.mp4",
                "ext": "mp4",
                "acodec": "none",
                "vcodec": "avc1.640028",
                "tbr": 2000,
                "protocol": "https",
            },
            {
                "format_id": "234",
                "manifest_url": "https://example.com/audio.m3u8",
                "ext": "mp4",
                "acodec": "mp4a.40.2",
                "vcodec": "none",
                "abr": 128,
                "protocol": "m3u8_native",
            },
        ]
        lease = lrr_extractor._extract_best_lease(formats_hls_only, "req-hls", {})
        self.assertIsNotNone(lease)
        self.assertEqual(lease["formatId"], "234")
        self.assertEqual(lease["resolutionMode"], "SEGMENTED_RESOURCE")
        self.assertEqual(lease["url"], "https://example.com/audio.m3u8")

        # 2. Direct muxed vs HLS audio -> must prefer direct muxed over segmented HLS
        formats_direct_muxed = [
            {
                "format_id": "234",
                "url": "https://example.com/audio.m3u8",
                "ext": "mp4",
                "acodec": "mp4a.40.2",
                "vcodec": "none",
                "abr": 128,
                "protocol": "m3u8_native",
            },
            {
                "format_id": "18",
                "url": "https://example.com/muxed.mp4",
                "ext": "mp4",
                "acodec": "mp4a.40.2",
                "vcodec": "avc1.42001E",
                "tbr": 350,
                "protocol": "https",
            },
        ]
        lease2 = lrr_extractor._extract_best_lease(formats_direct_muxed, "req-muxed", {})
        self.assertIsNotNone(lease2)
        self.assertEqual(lease2["formatId"], "18")
        self.assertEqual(lease2["resolutionMode"], "DIRECT_RESOURCE")
        self.assertEqual(lease2["mediaKind"], "MUXED_AUDIO_VIDEO")

    def test_probe_candidate_playable_rejects_midstream_403_and_promotes_hls(self):
        """When direct format 140 returns 206 for 0-4095 but 403 at 1.5MB, promote verified HLS 234."""
        info = {
            "formats": [
                {
                    "format_id": "140",
                    "url": "https://rr2---sn.googlevideo.com/videoplayback?itag=140&clen=4278422",
                    "ext": "m4a",
                    "acodec": "mp4a.40.2",
                    "vcodec": "none",
                    "abr": 129,
                    "protocol": "https",
                },
                {
                    "format_id": "234",
                    "url": "https://manifest.googlevideo.com/api/manifest/hls_playlist/index.m3u8",
                    "ext": "mp4",
                    "acodec": "mp4a.40.2",
                    "vcodec": "none",
                    "abr": 129,
                    "protocol": "m3u8_native",
                },
            ]
        }

        def fake_probe(url, headers, timeout=5):
            if "itag=140" in url:
                return False, 403
            if ".m3u8" in url:
                return True, 200
            return False, 403

        with patch.object(lrr_extractor, "_probe_url_playable", side_effect=fake_probe):
            ok = lrr_extractor._probe_candidate_playable(info)

        self.assertTrue(ok)
        self.assertEqual(len(info["formats"]), 1)
        self.assertEqual(info["formats"][0]["format_id"], "234")

    def test_probe_url_playable_detects_midstream_403_after_206_head(self):
        """Direct googlevideo URL returning 206 on 0-4095 and 403 on 1.5MB must fail probe."""
        import urllib.error
        import urllib.request

        class FakeResp:
            def __init__(self, status, headers, data):
                self.status = status
                self.headers = headers
                self._data = data

            def __enter__(self):
                return self

            def __exit__(self, *args):
                return False

            def read(self, n=-1):
                return self._data[:n] if n > 0 else self._data

        def fake_urlopen(req, timeout=5):
            rng = req.get_header("Range") or ""
            if rng == "bytes=0-4095":
                return FakeResp(206, {"Content-Range": "bytes 0-4095/4278422"}, b"x" * 128)
            raise urllib.error.HTTPError(req.full_url, 403, "Forbidden", {}, None)

        with patch.object(urllib.request, "urlopen", side_effect=fake_urlopen):
            ok, code = lrr_extractor._probe_url_playable(
                "https://rr2---sn.googlevideo.com/videoplayback?itag=140&clen=4278422",
                {"User-Agent": "Mozilla/5.0"},
            )

        self.assertFalse(ok)
        self.assertEqual(code, 403)


if __name__ == "__main__":
    unittest.main()
