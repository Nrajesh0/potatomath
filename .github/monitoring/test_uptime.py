import io
import unittest
from contextlib import redirect_stdout
from email.message import Message
from unittest.mock import Mock, patch

import uptime


class UptimeTests(unittest.TestCase):
    def setUp(self):
        client = patch("uptime.http.client.HTTPSConnection")
        self.connect = client.start()
        self.addCleanup(client.stop)
        self.connection = self.connect.return_value
        self.response = self.connection.getresponse.return_value
        self.response.status = 200
        self.response.headers = Message()
        self.response.headers["Content-Type"] = "application/json; charset=utf-8"
        self.response.read.return_value = b'{"ok":true,"service":"potatomath-api"}'
        self.response.getheader.return_value = "a" * 64

    def test_target_and_credentials(self):
        self.assertIsNone(uptime.probe())
        self.connect.assert_called_once_with("potatomath-api.byrj-dev.workers.dev", timeout=8)
        self.connection.request.assert_called_once_with("GET", "/health", headers={
            "Cache-Control": "no-cache", "User-Agent": "PotatoMath-Uptime/1"})
        self.response.read.assert_called_once_with(1025)
        self.connection.close.assert_called_once()

    def test_reject_redirects_and_errors_without_following(self):
        for status in (301, 302, 403, 429, 500, 503):
            self.response.status = status
            self.assertEqual(uptime.probe(), f"HTTP {status}")
        self.response.read.assert_not_called()

    def test_wrong_body_and_marker(self):
        self.response.getheader.return_value = "wrong"
        self.assertIsNotNone(uptime.probe())
        self.response.getheader.return_value = "f" * 64
        for body in (b"x"*1025, b"[]", b"invalid", b'{"ok":1,"service":"potatomath-api"}',
                     b'{"ok":true,"service":"other"}', b'{"ok":false,"service":"potatomath-api"}'):
            self.response.read.return_value = body
            self.assertIsNotNone(uptime.probe())
        self.response.headers.replace_header("Content-Type", "text/html")
        self.assertEqual(uptime.probe(), "unexpected content type")

    def test_outage_fails_without_leaking_response_or_exception(self):
        self.connection.request.side_effect = [TimeoutError("SECRET"), OSError("SECRET"), None]
        self.response.read.return_value = b"SECRET"
        pause = Mock()
        with redirect_stdout(io.StringIO()) as capture:
            code, message = uptime.monitor(pause=pause)
        self.assertEqual(code, 1)
        self.assertEqual(self.connection.close.call_count, 3)
        self.assertEqual([c.args[0] for c in pause.call_args_list], [15, 30])
        self.assertNotIn("SECRET", message + capture.getvalue())

    def test_transient_and_recovery(self):
        check = Mock(side_effect=["timeout", None])
        pause = Mock()
        self.assertEqual(uptime.monitor(check, pause), (0, "Healthy after retry"))
        pause.assert_called_once_with(15)
        code, message = uptime.monitor(lambda: None, previous="failure")
        self.assertEqual(code, 0)
        self.assertIn("Recovered", message)


if __name__ == "__main__":
    unittest.main()
