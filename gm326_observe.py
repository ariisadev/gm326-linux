"""Read cached GM326 descriptors or display a short, target-filtered usbmon trace."""
import argparse
from pathlib import Path
import subprocess
import sys

from gm326_linux import devices


def locate():
    matches = devices()
    if len(matches) != 1:
        sys.exit(f"Expected one 1a2c:9d01 device, found {len(matches)}.")
    return matches[0]


def is_target(line, bus, address):
    """Match the full bus and address fields, including zero-padded addresses.

    >>> is_target("ab 123 C Ii:3:004:1 0:8 8 = 02000000 00000000", 3, 4)
    True
    >>> is_target("ab 123 C Ii:3:014:1 0:8 8 = 00000000 00000000", 3, 4)
    False
    >>> is_target("ab 123 S Co:13:004:0", 3, 4)
    False
    """
    fields = line.split(maxsplit=4)
    if len(fields) < 4:
        return False
    endpoint = fields[3].split(":")
    return (len(endpoint) == 4 and endpoint[1].isdigit() and endpoint[2].isdigit()
            and int(endpoint[1]) == bus and int(endpoint[2]) == address)


def describe_setup(line):
    """Decode usbmon text control setup fields, when present."""
    fields = line.split()
    if len(fields) < 10 or fields[2] != "S" or fields[3][:2] not in ("Co", "Ci") or fields[4] != "s":
        return ""
    try:
        request_type, request, value, index, length = (int(x, 16) for x in fields[5:10])
    except ValueError:
        return ""
    if (request_type, request) not in ((0xA1, 1), (0x21, 9)):
        return ""
    kind = {1: "Input", 2: "Output", 3: "Feature"}.get(value >> 8, "unknown")
    operation = "GET_REPORT" if request == 1 else "SET_REPORT"
    return f"{operation} {kind} id={value & 255} interface={index} length={length}"


def current_address(dev, bus):
    """Revalidate identity on the same physical port after re-enumeration."""
    try:
        if ((dev / "idVendor").read_text().strip() == "1a2c"
                and (dev / "idProduct").read_text().strip() == "9d01"
                and int((dev / "busnum").read_text()) == bus):
            return int((dev / "devnum").read_text())
    except (OSError, ValueError):
        pass
    return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--capture", action="store_true",
                        help="use sudo for an eight-second read of the bus monitor")
    parser.add_argument("--include-input", action="store_true",
                        help="also print ordinary input transfers (may expose keystrokes)")
    args = parser.parse_args()
    dev = locate()
    bus = int((dev / "busnum").read_text())
    address = int((dev / "devnum").read_text())
    print(f"{dev.name} bus={bus} address={address}", flush=True)
    if args.capture:
        print("After sudo authentication, perform the agreed test action. "
              "Avoid other input for eight seconds.", flush=True)
        cmd = ["sudo", "timeout", "8", "cat", f"/sys/kernel/debug/usb/usbmon/{bus}u"]
        with subprocess.Popen(cmd, stdout=subprocess.PIPE, text=True) as monitor:
            for line in monitor.stdout:
                address = current_address(dev, bus)
                if address is None or not is_target(line, bus, address):
                    continue
                transfer = line.split()[3][:2]
                if not args.include_input and transfer in ("Ii", "Bi", "Zi"):
                    continue
                print(line.rstrip(), flush=True)
                description = describe_setup(line)
                if description:
                    print("  " + description, flush=True)
            status = monitor.wait()
        if status != 124:
            sys.exit(f"Monitor ended before the timeout (status {status}).")
        return

    for key in ("product", "version", "bcdDevice", "speed"):
        print(f"{key}={(dev / key).read_text().strip()}")
    print("usb_descriptors=" + (dev / "descriptors").read_bytes().hex())
    for hid in sorted(dev.glob("*:*/0003:*/report_descriptor")):
        data = hid.read_bytes()
        print(f"interface={hid.parent.parent.name} "
              f"driver={(hid.parent / 'driver').resolve().name} "
              f"descriptor_bytes={len(data)}")
        print(data.hex())


if __name__ == "__main__":
    main()
