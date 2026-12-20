import tempfile
import unittest
from pathlib import Path

import gm326_linux
from gm326_observe import current_address, describe_setup, is_target


class DiscoveryTests(unittest.TestCase):
    def test_port_identity_and_reenumeration(self):
        with tempfile.TemporaryDirectory() as root:
            dev = Path(root) / "3-4"
            dev.mkdir()
            for name, value in {"idVendor": "1a2c", "idProduct": "9d01",
                                "busnum": "3", "devnum": "4"}.items():
                (dev / name).write_text(value)
            self.assertEqual(gm326_linux.devices(Path(root)), [dev])
            self.assertEqual(current_address(dev, 3), 4)
            (dev / "devnum").write_text("9")
            self.assertEqual(current_address(dev, 3), 9)
            (dev / "idProduct").write_text("0001")
            self.assertIsNone(current_address(dev, 3))
            self.assertEqual(gm326_linux.devices(Path(root)), [])

    def test_ui_color(self):
        self.assertEqual(gm326_linux.ui_color("#FFFFDD"), 0x00DDFFFF)
        self.assertEqual(gm326_linux.ui_color("123456"), 0x00563412)
        with self.assertRaises(ValueError):
            gm326_linux.ui_color("FFFFFF00")

    def test_usbmon(self):
        line = "abc 123 S Co:3:009:0 s 21 09 0307 0001 0008 8 = 07000000 00000000"
        self.assertTrue(is_target(line, 3, 9))
        self.assertFalse(is_target(line, 3, 4))
        self.assertEqual(describe_setup(line), "SET_REPORT Feature id=7 interface=1 length=8")
        self.assertEqual(describe_setup(line.replace("21 09", "a1 01")),
                         "GET_REPORT Feature id=7 interface=1 length=8")
        self.assertEqual(describe_setup("abc 123 C Ii:3:009:1 0:8 8 = 00000000 00000000"), "")
        self.assertEqual(describe_setup(line.replace("0307", "oops")), "")


if __name__ == "__main__":
    unittest.main()
