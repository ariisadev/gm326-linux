# Route to static white

## Current result

Static white remains unverified on this board. The observed steady preset retained multiple colours. The physical LED part, wiring and controller are still unidentified. There is a concrete host-side limitation worth investigating before any USB write.

## What the vendor application actually sends

In DeviceDriver.exe, function 0x0041AD20 gets a key colour from XYUI, saves key records including the colour to the local database, then constructs a buffer for 0x00437F30. In the nonzero key-index branch the only value derived from GetKeyColor in that buffer is the Boolean result of `color != 0`. The buffer begins `07 12 34 56 78`, followed by the low byte of the key index and that Boolean. The rest is zero in the reconstructed code. These are host buffer bytes from static analysis. Their device effect has not been verified. In particular, this branch does not send three colour channels.

The related mode-selection handler at 0x0041B5B0 builds a different 07-prefixed buffer and updates the UI colour separately. The handler at 0x0041A010 loads key_rgb values from SQLite into the UI. A UI colour or a database column alone cannot establish physical RGB control. Other paths may exist.

## Transport and collection selection

0x00437F30 copies 64 bytes and calls 0x004394B0, which uses the dynamically resolved HidD_SetFeature with length 64. A separate path, 0x00438000 to 0x004393D0, uses WriteFile with 65 bytes or the collection's larger output length. The latter is not a Feature request. Both routes use a handle from a device-list entry at offset 0x414.

At 0x00433E00, disassembly around 0x00433FCC passes a buffer to HidP_GetCaps. After success it checks the first two 16-bit fields for usage 1 and usage page 0xFFFF. This corrects the earlier interpretation of the stack locals as page 0xFF00. Microsoft documents the field order in [HIDP_CAPS](https://learn.microsoft.com/en-us/windows-hardware/drivers/ddi/hidpi/ns-hidpi-_hidp_caps). The observed Linux descriptor has vendor pages 0xFF00 and 0xFF01. We have not proved that this enumeration function opens the handle used by the lighting path on this board. The 64-byte buffer also differs from the observed eight-byte Feature 7. Microsoft specifies that the feature buffer length comes from the collection's capabilities in [HidD_SetFeature](https://learn.microsoft.com/en-us/windows-hardware/drivers/ddi/hidsdi/nf-hidsdi-hidd_setfeature). Do not truncate or replay the buffer.

## Hardware routes

| Route | Evidence needed | Feasibility |
| --- | --- | --- |
| Stock firmware | Exact collection and a verified model-specific command with a reversible effect | Unresolved. The observed key handler sends a Boolean, which weakens the arbitrary RGB hypothesis for that path. |
| Replacement firmware | MCU marking, datasheet, LED driver and matrix routing, flash map, verified backup and recovery | Could enable white if the populated LEDs and wiring support it. Firmware cannot add missing emitters. |
| LED replacement | LED footprint, polarity, forward voltage, current limiting and driver topology | White emitters may replace fixed-colour emitters if electrically compatible. Requires soldering and explicit approval. |
| Separate LED driver | Accessible LED connections, channel isolation, power budget and physical space | Could provide independent control with new wiring and firmware or a separate controller. Higher mechanical and electrical risk. |

First obtain clear photographs of both PCB sides and one LED package, with the keyboard unplugged. A keycap-only view may reveal the LED package but cannot establish routing. Record board revision and chip markings. Compare the same emitter across built-in effects. Any opening, electrical probing or modification needs a separate plan and approval. No replacement design is validated yet.

## Reproduce the offline trace

Use the vendor files matching [input hashes](input-sha256.txt) in a separate Ghidra project. From the repository root, with the project already imported as `GM326` in `PROJECT_DIR`:

```sh
ghidra-analyzeHeadless PROJECT_DIR GM326 -process DeviceDriver.exe -readOnly -noanalysis -scriptPath analysis -postScript Selected.java selected.txt 0041ad20 0041b5b0 00437f30 004394b0 00438000 004393d0 00433e00
ghidra-analyzeHeadless PROJECT_DIR GM326 -process DeviceDriver.exe -readOnly -noanalysis -scriptPath analysis -postScript GetColorReferences.java color-refs.txt
ghidra-analyzeHeadless PROJECT_DIR GM326 -process DeviceDriver.exe -readOnly -noanalysis -scriptPath analysis -postScript SqlReferences.java sql-refs.txt
objdump -d -Mintel --start-address=0x433fcc --stop-address=0x434026 DeviceDriver.exe
```

The disassembly command assumes the matching vendor executable is in the current directory. Addresses are image virtual addresses. Decompiled locals may overlap, so check the instructions when byte layout matters. No USB writes, Windows execution or firmware operations were performed.

## Phase 2 · RGB data flow

**CONFIRMED** — The apply path at 0x004212D0 dispatches queue type 8 to 0x00421CD0. It loads light ID 0x80 through 0x00405C30, then sends one host buffer per non-null record via 0x00437F30. The only value derived from key_rgb is a signed 32-bit comparison with zero. The x86 instruction at 0x00421DA6 compares the full field and setg at 0x00421DB3 stores the result. For 0x00FFFFFF, the result is 1. For 0x000000FF, it is also 1. This path loses the channel information.

~~~text
XYUI key item (+0x04 index, +0x2C colour)
  -> 0041AD20: GetKeyItems -> 20-byte rows -> 00405970 -> SQLite key_rgb
  -> 0041AD20: GetKeyColor -> nonzero flag -> 00437F30
SQLite key_rgb -> 00405C30 -> 00421CD0 -> signed > 0 -> 00437F30
  -> 004394B0 -> HidD_SetFeature(handle, buffer, 64)
~~~

The first branch requires event 2 and config_func bit 0x100. The immediate edit uses != 0 and the apply loop uses signed > 0. They agree for ordinary 24-bit values. The UI can hold 0xFFFFFF. In XYUI 0x10027990, drawing rearranges the low three bytes into an opaque ARGB value. This supports UI packing 0x00BBGGRR and the white value 0x00FFFFFF. Channel order on the wire remains unknown.

The 0x00421CD0 host sequence is reconstructed below. Each call supplies a 64-byte buffer with a zero-filled tail. These are **offline host buffers**, with no verified USB mapping. Do not send them to the keyboard.

| Stage | Leading bytes | Derivation |
| --- | --- | --- |
| Start | 07 12 34 56 78 00 00 | Zero-initialized buffer and fixed prefix |
| Each row | 07 12 34 56 78 KK BB | KK is low byte of key_code, BB is signed key_rgb > 0 |
| Finish | 07 12 34 56 78 FE 00 | Fixed final buffer |

~~~python
# Host-side reconstruction only
prefix = bytes.fromhex("07 12 34 56 78")
buffers = [prefix + bytes([0, 0])]
for row in rows:
    buffers.append(prefix + bytes([row.key_code & 255, int(row.key_rgb > 0)]))
buffers.append(prefix + bytes([0xFE, 0]))
# Each buffer is padded to 64 bytes.
~~~

**STRONGLY SUPPORTED** — XYUI 0x10026D50 toggles a key between zero and 0xFFFF00 in keyboard control mode 0x67, then dispatches a UI event. DeviceDriver 0x0041A010 and 0x0041B5B0 restore stored colours through SetKeyColor. The six buttons initialized at 0x00423270 hold 0xFF, 0xFF00, 0xFF0000, 0xFFFF, 0xFF00FF and 0xFFFF00. The mode-edit handler 0x0041B440 stores a palette **index**. This supports preset selection and per-key enable data in the inspected paths. It leaves the physical meaning of the index unverified.

**HYPOTHESIS** — The firmware may use a preset palette plus an enable mask, or another command or device variant may carry true RGB. No channel serializer for the stored key_rgb was found among the direct transport callers examined. Indirect calls and driver transformations remain open.

### Static white

| Question | Finding |
| --- | --- |
| Can the UI hold white? | **CONFIRMED**. SetLightModeColor at 0x1001D3D0 writes 0xFFFFFF in its alternate branch. |
| Can the traced apply path serialize white? | **CONFIRMED** it serializes a positive flag for white, indistinguishable from red or any other positive 24-bit value. |
| Is there room in a report? | The observed Feature 7 has seven payload bytes. Three channel bytes could fit in principle. Their meaning is **UNVERIFIED**. The vendor helper instead supplies 64 bytes. |
| Can the MCU receive RGB or drive white? | **UNVERIFIED**. The MCU, LEDs and wiring are unidentified. |
| Does stock firmware support white? | **UNVERIFIED**. No tested white command or physical white result exists. |

### Next experiment for approval

Propose one eight-second passive usbmon observation while Ari presses Fn+backslash once and watches the same key before and after the effect settles. This changes the built-in effect and may persist. It is an active user action requiring approval. The existing gm326_observe.py --capture reads the bus monitor with sudo and prints only the target's events. Avoid other typing or reconnecting.

Expected host request is **none** from the observer. On Linux, expect normal interrupt IN reports and no host SET_REPORT attributable to the shortcut. Exact input bytes and any device responses are unknown. A control transfer, if observed, needs separate attribution. Record whether the same emitter changes hue or only intensity. This can distinguish a fixed-hue observation from a changing-hue observation and test onboard effect handling. It cannot establish arbitrary RGB or the vendor's wire format.

Risk is limited to the built-in effect change and exposure of target keystrokes to the terminal. Record the original effect first. Cycle back with Fn+backslash if needed. Fn+Backspace selects steady mode according to the manual, and may not restore the original effect. No reset or firmware operation is proposed. **Wait for explicit approval before running the capture or asking Ari to press the shortcut.**

### Host structures and initialization

**CONFIRMED** — The 32-bit application uses the following 0x34-byte lighting record. The SQL bindings at 0x00405010 and 0x004051C0 establish the field names. The name is a host string object, not a wire string.

| Offset | Field |
| --- | --- |
| 0x00, 0x04, 0x08 | light_id, profile, name |
| 0x0C, 0x10, 0x14 | mode, brightness, speed |
| 0x18, 0x1C, 0x20 | direction, colorful, colorindex |
| 0x24, 0x28, 0x2C, 0x30 | color_value, config_func, reserved, status |

0x00419D50 initializes a record from host constants and inserts it with 0x00405010. The 16-byte constant at 0x005543B0 contains direction 0, colorful 1, colorindex 0 and color_value 0x00FFFFFF. The x86 store at 0x00419DE6 places it at record offset 0x18. Other initialization paths exist, including 0x00417850. 0x00405500 reads the record by profile and mode. The inspected 0x0041A8B0 mode builder uses colorindex and skips color_value. 0x004051C0 can save color_value, although its four direct callers examined here edit brightness, speed, direction and colorindex.

The separate 20-byte SQLite row at 0x00405C30 has five 32-bit fields in order keylight_id, profile, light_id, key_code, key_rgb. The first field is the row ID. 0x00405970 writes the last four fields to t_key_light_data. The UI item is a different object, with index at +0x04 and colour at +0x2C. 0x10026040 reads the colour, 0x100261C0 writes it and 0x10025F10 resets all items. 0x10027990 draws it. The field scan also found the input toggle at 0x10026D50. The 0x0041AD20 save path collects these values before its immediate flag command.

~~~text
default 00FFFFFF -> lighting record color_value -> SQLite
UI click in mode 67 -> 0 or 00FFFF00 -> key item +2C
  -> 0041AD20 -> key_rgb -> 00421CD0 -> positive flag
~~~

The diagram describes distinct stored fields. It does not establish a path from color_value to key_rgb or to USB. The direct caller scan found no RGB channel packing in the examined transport builders. The 1024-byte IOCTL path is a macro path and remains separate.

The complete SQL schema and references can be listed with ConfigReferences.java and SqlReferences.java. SymbolRefs.java lists direct imported-method references, including the sole GetKeyColor call in DeviceDriver.exe at 0x0041AEEE. TransportFlows.java lists direct calls to the specified targets. These tools do not resolve every indirect call or arbitrary pointer alias.

## Approved passive capture

Ari supplied a target-filtered capture during the proposed Fn+backslash trial. The [sanitized events](../usbmon-samples.tsv) show five successful eight-byte all-zero interrupt-IN completions on endpoint 1 and five submissions. No control transfer appears in the supplied lines. The address was 9 during this trial. Ari could not tell whether the G key changed hue or saw no visible change. The trace alone cannot verify the shortcut or identify the lighting effect. No RGB payload was observed. The visual comparison is inconclusive.

## Warm-white follow-up

The target is now `#FFFFDD`. The [redirection report](investigation-redirection.md) traces the frame-data lead, compares the Windows filter with the application wrappers, and describes the updated observer and offline Linux utility. No physical warm-white result has been observed.
