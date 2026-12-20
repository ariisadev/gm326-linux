"""Hash selected local vendor files without executing them."""
import argparse
import hashlib
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("app", type=Path)
    args = parser.parse_args()
    for name in ("DeviceDriver.exe", "XYUI.dll", "DeviceDriver.lib", "XYUI.lib",
                 "driver/x86/vhidflt.sys", "driver/x64/vhidflt.sys",
                 "db/lightlayer_v1.data", "config.xml", "layouts/KB-K102.xml"):
        path = args.app / name
        print(hashlib.sha256(path.read_bytes()).hexdigest(), name)


if __name__ == "__main__":
    main()
