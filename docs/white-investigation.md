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
