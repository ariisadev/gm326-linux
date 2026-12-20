"""Discover GM326 interfaces using cached sysfs attributes only."""
import argparse
import hashlib
import re
from pathlib import Path
import sys

USB = Path("/sys/bus/usb/devices")


def devices(root=USB):
    matches = []
    for dev in root.iterdir():
        try:
            if ((dev / "idVendor").read_text().strip() == "1a2c"
                    and (dev / "idProduct").read_text().strip() == "9d01"):
                matches.append(dev)
        except OSError:
            continue
    return sorted(matches)


def interfaces(dev):
    for descriptor in sorted(dev.glob("*:*/0003:*/report_descriptor")):
        hid = descriptor.parent
        iface = hid.parent
        data = descriptor.read_bytes()
        nodes = sorted(node.name for node in hid.glob("hidraw/hidraw*"))
        yield (iface / "bInterfaceNumber").read_text().strip(), hid.name, nodes, data


def ui_color(value):
    """Pack RGB as the vendor UI's 00BBGGRR value, for offline inspection only."""
    if not re.fullmatch(r"#?[0-9a-fA-F]{6}", value):
        raise ValueError("Expected six hexadecimal RGB digits, optionally prefixed by #.")
    r, g, b = bytes.fromhex(value.lstrip("#"))
    return r | (g << 8) | (b << 16)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--color", help="show the offline vendor UI value for an RGB colour")
    args = parser.parse_args()
    if args.color is not None:
        try:
            print(f"UI value=0x{ui_color(args.color):08X}; USB encoding unverified")
        except ValueError as error:
            parser.error(str(error))
        return 0
    matches = devices()
    for dev in matches:
        print(f"{dev.name} bus={int((dev / 'busnum').read_text())} "
              f"address={int((dev / 'devnum').read_text())}")
        for number, hid, nodes, data in interfaces(dev):
            digest = hashlib.sha256(data).hexdigest()
            print(f"  interface={number} hid={hid} hidraw={','.join(nodes) or '-'} "
                  f"descriptor_bytes={len(data)} sha256={digest}")
    if not matches:
        print("No 1a2c:9d01 device found.", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except OSError as error:
        sys.exit(str(error))
