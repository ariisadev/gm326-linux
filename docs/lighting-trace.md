# Lighting and transport trace

## Result

**UNVERIFIED** — Uniform white remains untested. The strongest new evidence is the application's colour-to-widget path and a separate driver control path. Their connection has not been established. The GM326's LED circuitry and controller remain unidentified.

All addresses refer to the same DeviceDriver.exe and XYUI.dll hashes in [input-sha256.txt](input-sha256.txt). Ghidra 12.2 was run on an isolated project with read-only processing for this pass. No Windows program, driver or keyboard command was executed.

## Colour selection and storage

**CONFIRMED** — DeviceDriver.exe at 0x0041A010 calls SetKeyColor with two values read from offsets 0x0C and 0x10 of an item. At 0x0041B5B0 a similar loop calls SetLightModeColor with zero, then SetKeyColor for each non-null item. Ghidra identifies the imported methods at 0x0053758C and 0x005375A8. The argument meanings are supported by the DLL's implementation.

In XYUI.dll, SetKeyColor at 0x100261C0 searches its item pointer array for the matching index at offset 4 and stores the colour at offset 0x2C. SetLightModeColor at 0x1001D3D0 stores the supplied value for argument zero and 0xFFFFFF otherwise. It can invoke a virtual callback at offset 0x18 of another object's table. SetKeyColor returns after the store. A colour stored in a UI object can be a preview or a pending configuration.

```text
DeviceDriver 0041A010 / 0041B5B0
  -> XYUI SetLightModeColor / SetKeyColor
     -> KeyboardCtrl item colour at +0x2C
     -> optional virtual callback (SetLightModeColor)
        ? device-specific serializer
```

Simplified interpretation of SetKeyColor

```python
for item in items:
    if item is not None and item.index == index:
        item.color = color
        break
```

The packed integer's channel order remains unknown. White is 0xFFFFFF in either RGB or BGR packing, so this constant cannot distinguish them. Trace the colour picker and byte extraction before assigning channel names. At 0x10025CD0 speed inputs 0–3 become 5–2, with other inputs becoming 1. This is a host field at +0x1DC. Brightness and speed wire encodings remain unverified.

## Windows transport routes

**CONFIRMED** — At 0x00437F30 a helper copies sixteen 32-bit words into a 64-byte buffer and calls 0x004394B0. That function calls the pointer stored at 0x00570564. Initialization at 0x00438CF0 resolves that pointer to HidD_SetFeature from hid.dll. This is a distinct transport route from the direct WriteFile wrapper at 0x0041FA90.

```text
00437F30 -> 004394B0 -> HidD_SetFeature (via resolved pointer)
                             64-byte buffer
```

The first helper selects a device from a host list using an index and checks the associated pointer. Its second argument is not shown being used in the decompilation. The buffer copy alone does not establish a GM326-specific report. A Windows HID API buffer includes the report ID in byte zero. A 64-byte SetFeature call would ordinarily imply a class feature request, whose supported length depends on the selected collection. The observed GM326 Feature 7 has eight bytes including ID. A separate collection, device variant or filter translation could account for the difference. The precise handle and report ID for this route remain unverified.

**CONFIRMED** — Another route at 0x0042BB70 calls 0x00404820, which queries t_key_macro_data by profile and function layer. It builds records of four bytes, with a 16-bit value followed by 07 and a flag byte ORed with 02, and passes a 0x400-byte host buffer to 0x0040E330 with control code 0x22A000. The wrapper calls DeviceIoControl. The preceding call uses a 0x100-byte buffer and the same control code. These lengths describe host buffers. The database query makes a macro-related interpretation plausible. The meaning of 07 and the flags remains unverified.

```text
0042BB70 -> 00404820 -> SQLite t_key_macro_data
         -> 0040E330 -> DeviceIoControl(handle, 0x22A000, buffer, 1024, ...)
```

A four-byte record as reconstructed by Ghidra

| Offset | Value | Evidence |
| --- | --- | --- |
| 0–1 | 16-bit field from item +0x0C | Little-endian store on x86 |
| 2 | 07 | Literal in the record builder |
| 3 | existing byte OR 02 | Zero-initialized buffer before the loop |

The bundled driver INF names 1A2C:9D01 interfaces 0 and 1, plus other devices. The app uses a private Windows control code. Its translation to USB remains unverified. Direct byte searches found no literal 0x22A000 in either driver binary. Compiler arithmetic or framework dispatch can obscure a control-code comparison. Further work needs driver dispatch analysis. No driver was installed.

The 0x0041FA90 wrapper builds a 64-byte buffer starting with 05, optionally followed by an argument byte, then calls WriteFile. References lead through a data pointer at 0x0054DDC8 and numerous functions. A direct connection between that wrapper and the RGB methods remains unproven. The SetFeature route above provides a separate lead.

## What remains to trace

1. Follow the colour picker and the callback at KeyboardCtrl +0x18 to the concrete device implementation. Resolve which model/type dispatch branch is selected for type 101.
2. Follow the selected serializer to the buffer passed to HidD_SetFeature or DeviceIoControl. Identify channel extraction, mode, brightness, speed and report ID using actual stores and shifts.
3. Identify the handle opened for the selected collection. Trace filter dispatch and any transformation to USB. Verify the resulting report against the cached descriptor.
4. Only after a specific reversible command is established, propose a single active experiment with exact bytes, effects and risks for approval. A white result on the actual board is required to establish success.

## Hardware and custom firmware

**STRONGLY SUPPORTED** — The product describes rainbow LEDs and six colours. The observed steady mode retained different colours. Physical fixed-colour LEDs or tied channels could explain this. Host RGB fields can be shared across models. [Product specifications](https://newmen.vn/san-pham/ban-phim-co-newmen-gm326/)

**UNVERIFIED** — Identify the MCU marking, PCB revision, LED package and channel routing from same-revision photographs. A single-colour LED cannot emit white through software alone. RGB packages require independent channel connections and a capable driver. If present, assess MCU flash layout, protected regions, bootloader and documented readback before designing firmware. Map switch matrix, LED drive, USB and persistent settings. Select a compatible framework only after identifying the MCU and its USB support. Implement and test matrix scanning and lighting on a spare or simulator, then verify recovery and stock backup before requesting approval to flash. See [firmware preservation](../FIRMWARE.md).

## Reproduce

Copy the scripts into the Ghidra script directory or pass their directory with `-scriptPath`. Use a separate analysis project imported from the matching files. The following commands assume the project already contains DeviceDriver.exe and the working directory is the repository root.

```sh
ghidra-analyzeHeadless PROJECT_DIR GM326 -process DeviceDriver.exe -readOnly -noanalysis -scriptPath analysis -postScript ColorReferences.java color-refs.txt
ghidra-analyzeHeadless PROJECT_DIR GM326 -process DeviceDriver.exe -readOnly -noanalysis -scriptPath analysis -postScript Selected.java selected.txt 0041a010 0041b5b0 00437f30 004394b0 00438cf0 0042bb70 00404820 0040e330
ghidra-analyzeHeadless PROJECT_DIR GM326 -process DeviceDriver.exe -readOnly -noanalysis -scriptPath analysis -postScript Callers.java 0041fa90 callers.txt
```

ColorReferences lists direct references to named imports. Selected exports approximate C. Callers follows direct call references up to three levels with a 60-function limit. GlobalRefs lists references to a data address. Indirect calls can escape static reference analysis. Zword was checked again and remains unavailable in the command environment.

No active protocol experiment was performed. No Linux writer or replacement firmware is ready for use.
