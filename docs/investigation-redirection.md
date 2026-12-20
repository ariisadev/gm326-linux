# Warm-white investigation

Target `#FFFFDD` means RGB 255, 255, 221. The keyboard has not displayed this colour in a verified test. This investigation used static analysis and cached Linux sysfs attributes. No vendor binary ran and no USB configuration was sent.

## Capture audit

**CONFIRMED** — The old observer matched bus and device address, across endpoints and interfaces. It could show interrupt OUT and control submissions, including HID Feature requests, when present in the monitored bus stream. It also printed ordinary interrupt IN reports from both interfaces. It did not decode setup packets or follow address changes. An address reused by another device could be misattributed.

The last supplied trial contained five all-zero, eight-byte interrupt-IN completions on endpoint 1 and their submissions. No control or OUT event appeared in the supplied lines. The visual result was inconclusive. This establishes only what was present in that window. Linux usbmon cannot observe a Windows application's traffic or internal keyboard activity. The text format can omit or truncate data. [Kernel usbmon documentation](https://docs.kernel.org/usb/usbmon.html)

**CONFIRMED** — The revised observer follows the original physical port on the same bus and rechecks VID/PID for each event. It suppresses ordinary input transfers by default and decodes HID GET_REPORT and SET_REPORT setup fields when available. `--include-input` restores input visibility. Re-enumeration can still cause gaps while sysfs identity is unavailable. Moving ports or buses requires restarting. Control traffic can contain sensitive data. Review output before sharing. Capture is optional, requires sudo, and should only be run for an approved experiment.

## RGB data flow

**CONFIRMED** — The following describes host memory and database paths. Addresses refer to the vendor binaries listed in [input hashes](input-sha256.txt).

~~~text
XYUI 100261C0 -> item +0x2C (per-key value)
XYUI 1001D3D0 -> all item colours, or 00FFFFFF
DeviceDriver 0041AD20 -> 00405970 -> t_key_light_data.key_rgb
                     -> 00437F30: positive/nonzero flag in host buffer
SQLite -> 00405C30 -> 00421CD0: signed > 0 -> 00437F30
00437F30 -> 004394B0 -> HidD_SetFeature(handle, buffer, 64)

t_light_frames -> 00407780: five 32-bit fields
               -> 0041A010: low byte of field at +0x10
               -> XYUI 10025C00: copy into UI-owned byte array
~~~

The frame table columns are `frames_id, light_id, frameIndex, key_value, rgb_value`. The direct caller scan found 0041A010 calling 00407780. The copied byte goes to the UI on the inspected branch. The field name alone does not establish its meaning in that branch or a path to USB. The supplied database contains empty `t_light_frames` and `t_default_light_frames` tables. Other indirect uses remain **UNVERIFIED**.

The separate lighting record is 0x34 bytes, with `colorindex` at +0x20 and `color_value` at +0x24. The 0041A8B0 mode builder uses the index. The examined UI palette contains six values, and the mode edit handler at 0041B440 saves an index. See [lighting trace](lighting-trace.md) for mode, brightness and transport details. The 20-byte key row stores its full colour at +0x10. The traced per-key apply path collapses positive colours to one flag, so red and warm white produce the same flag.

**STRONGLY SUPPORTED** — The UI value follows Windows COLORREF ordering, `00BBGGRR`. Warm white is `00DDFFFF`. The UI can hold the value. The traced flag command cannot preserve it. No inspected serializer demonstrates three channel bytes for this board. The six UI presets do not establish the electrical LED design.

## Windows transport and filter

**CONFIRMED** — 00437F30 and 00438130 use a 64-byte host buffer with HidD_SetFeature. 00438000 uses a separate WriteFile path. 0042BB70 loads macro rows through 00404820 and calls 0040E330 with IOCTL 0x22A000 and a 1,024-byte buffer. The preceding call uses 256 bytes. No RGB read was found in that macro path.

The x64 vhidflt.sys callback at 140002110 checks 0x220003 and dispatches on additional request fields. The handler at 140001A60 references 0x226040, parses report-descriptor data through 140003084, and may reference 0x226044. The helper at 140002594 locates a lower target for an IOCTL. These observations do not establish translation of the application's 0x22A000 or 64-byte Feature buffer. The filter INF lists both GM326 interfaces and a separate root virtual device. DeviceDriver.lib contains import thunks for DeviceDriver.exe, including SQLite imports. It supplies no independent transport implementation in the inspected archive.

Linux interface 1 exposes Feature 7 and Output 7 with seven payload bytes each, plus the report ID. There is no interrupt OUT endpoint. A host API buffer length does not establish a USB transfer length. The 64-byte buffer beginning with 07 cannot be safely truncated or replayed. The earlier approved read returned `07 01 16 00 00 00 00 00`; its field meanings remain unknown. The Windows collection handle and any filter-created descriptor or translation for the lighting call remain **UNVERIFIED**.

## Linux utility and next investigation

~~~sh
python gm326_linux.py
python gm326_linux.py --color '#FFFFDD'
python -m unittest discover -s tests -v
~~~

The first command reads cached sysfs identity and descriptor hashes. It does not open hidraw. The second prints only the offline UI value. There is no configuration or transport write command. Tests cover port identity, address changes, setup decoding and colour packing.

The next useful static step is to trace descriptor modification and handle selection through the filter and application enumeration. Compare the selected Windows collection's capabilities against the cached Linux descriptor. An existing reference capture tied to a known colour change could then establish actual USB bytes. Obtaining a new active reference requires separate approval. The controller, LED package and channel wiring remain unidentified. Custom firmware feasibility depends on those parts and a verified recovery path. No flashing or hardware modification is proposed.

## Reproduce the static checks

Use a locally imported, analysed Ghidra project containing the matching binaries. These commands decompile existing functions without modifying the project.

~~~sh
ghidra-analyzeHeadless PROJECT_DIR GM326 -process DeviceDriver.exe -readOnly -noanalysis \
  -scriptPath analysis -postScript TransportFlows.java frames.txt 00407780 00402c60
ghidra-analyzeHeadless PROJECT_DIR GM326 -process vhidflt.sys -readOnly -noanalysis \
  -scriptPath analysis -postScript Selected.java filter.txt 140002110 140001a60 140002594 140003084
ar t /path/to/DeviceDriver.lib
objdump -t /path/to/DeviceDriver.lib
~~~

The driver addresses apply to the x64 image. Direct references can miss indirect calls and aliased fields. The supplied tools do not establish firmware behavior or electrical capability.
