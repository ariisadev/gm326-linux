"""One fixed GET_REPORT for the descriptor measured on Arch Linux x86-64."""
import argparse
import fcntl
import hashlib
import os
from pathlib import Path
import platform
import sys


def verified_node():
    matches = []
    for node in Path("/sys/class/hidraw").glob("hidraw*"):
        hid = (node / "device").resolve()
        iface = hid.parent
        if not (iface / "bInterfaceNumber").is_file():
            continue
        dev = iface.parent
        if ((iface / "bInterfaceNumber").read_text().strip() != "01"
                or (dev / "idVendor").read_text().strip() != "1a2c"
                or (dev / "idProduct").read_text().strip() != "9d01"):
            continue
        digest = hashlib.sha256((hid / "report_descriptor").read_bytes()).hexdigest()
        if digest == "422a5044992d4ca2505dbef47810bcb7fc19004cbedbf38bfd991928abefe376":
            matches.append(node)
    if len(matches) != 1:
        sys.exit(f"Expected one matching interface and descriptor, found {len(matches)}.")
    return matches[0]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--read-once", action="store_true",
                        help="issue the single feature read after verification")
    args = parser.parse_args()
    if sys.platform != "linux" or platform.machine() != "x86_64":
        sys.exit("This ioctl encoding was verified on Linux x86-64.")
    node = verified_node()
    path = Path("/dev") / node.name
    print(f"{path}  1a2c:9d01  interface 1  Feature 7  requested length 8", flush=True)
    if not args.read_once:
        return
    with path.open("rb", buffering=0) as device:
        number = os.fstat(device.fileno()).st_rdev
        opened = Path(f"/sys/dev/char/{os.major(number)}:{os.minor(number)}")
        if opened.resolve(strict=True) != verified_node().resolve(strict=True):
            sys.exit("Opened device no longer matches the verified target.")
        report = bytearray([7]) + bytearray(7)
        # HIDIOCGFEATURE(8), checked against the Arch linux/hidraw.h UAPI.
        count = fcntl.ioctl(device, 0xC0084807, report)
        print(f"Returned {count} bytes: {report[:count].hex(' ')}")


if __name__ == "__main__":
    try:
        main()
    except OSError as error:
        sys.exit(str(error))
