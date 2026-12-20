# GM326 technical research report

## 1. Executive summary

**CONFIRMED** — The tested keyboard identifies as 1A2C:9D01. Its documented steady mode displayed multicolour lighting. The vendor package maps this ID to KB-K102 and contains host-side colour manipulation methods. Ghidra analysis has identified a candidate 64-byte Windows write wrapper. Its connection to the lighting serializer remains unproven.

**UNVERIFIED** — Static white, arbitrary RGB, per-key physical colour control, the full command format and firmware readback. The physical board and its controller remain unidentified.

## 2. Scope

Investigate the working stock keyboard on Arch using cached descriptors, previously approved observations and offline inspection of NEWMEN GM326 1.0.3.1. Preserve the existing Ghidra project. Windows executables and drivers were never run or installed. No new USB requests, writes or flashes were issued in this phase.

## 3. Hardware overview

The board connects over USB at 1.5 Mbit/s. A USB vendor ID identifies a registrant and cannot identify the silicon. LED packages, wiring, MCU, storage and programming pads require physical evidence. The software model name is an additional identifier for finding matching documentation.

## 4. USB and HID fundamentals

USB enumerates a device by reading descriptors, which describe its interfaces and endpoints. HID adds a report descriptor defining the format of messages. An endpoint is a logical USB data destination. An IN endpoint carries data toward the host. A control transfer uses endpoint zero for requests and replies.

```text
Keyboard switches -> MCU -> HID input -> Linux
Host application -> HID control/output -> MCU -> unknown LED circuitry
```

The second path illustrates a possible configuration route. Its lighting commands are still unknown.

## 5. Initial identification

The cached [snapshot](../descriptor-snapshot.txt) records USB 1.10 and device revision 0x0116. The [prior report](../README.md) contains the Shift and Fn+Backspace observations. The latter produced steady multicolour light on the owner's unit.

## 6. Descriptor analysis

**CONFIRMED** — Interface 0 is a boot keyboard with eight input bytes on 0x81. Interface 1 uses 0x82 and includes consumer, system, keyboard and vendor collections. Its vendor page 0xFF01 contains Feature and Output report ID 7, each with seven data bytes. A numbered report includes its ID as the first byte. Both interrupt endpoints have an eight-byte maximum packet. The descriptor does not name command fields.

## 7. Feature and Output reports

Feature reports carry device state via HID class requests. Output reports carry host-to-device data. The approved Feature 7 read returned:

```text
07 | 01 16 00 00 00 00 00
ID | seven payload bytes
```

**HYPOTHESIS** — 01 16 may encode revision 1.16. One sample cannot establish this. Output 7 is declared, and its payload has never been verified. See the prior report for the exact read conditions.

## 8. Manufacturer software architecture

**CONFIRMED** — config.xml identifies Newmen GM326, type 101, layout KB-K102, VID 1A2C and PID 9D01. DeviceDriver.exe imports XYUI.dll. Both are 32-bit Windows PE files. The DLL exports KeyboardCtrl methods including SetLightModeColor, SetKeyColor, SetLightModeData, SetLightSpeed and ResetAllItemsColor. A PE export is a named entry point another program can call.

KB-K102.xml declares rgb_keyboard=1, brightness_max=5 and speed_max=5. Its active light entries have modes 1–19, with mode 20 commented out. Key entries contain key_index and light_index. These are host configuration fields. The XML also names a firmware executable, but the supplied firmware directory is empty. The filename alone does not identify this board's MCU.

The lightlayer_v1.data file is SQLite. Its frame tables contain light_id, frameIndex, key_value and rgb_value and both have zero rows in this copy. The schema describes storage for host-side frames.

## 9. Ghidra methodology

Ghidra imported each PE into a separate project and analyzed x86 code. The scripts in ../analysis export selected decompilations and references. Addresses below are virtual addresses at the DLL's preferred base 0x10000000 or the executable's preferred base 0x00400000. Relative offsets subtract that base. A rebase changes displayed addresses.

The decompiler reconstructs approximate C from machine instructions. Local variable names and types are inferred. Check assembly and references before treating a reconstructed type as definitive.

## 10. Zword methodology

Zword was unavailable in the command environment. No Zword analysis was performed. GNU objdump supplied PE import/export tables and llvm-undname decoded Microsoft C++ symbol names. The Ghidra scripts provide the implementation analysis. A future Zword pass can independently inspect strings and file structure using the recorded hashes.

## 11. Decompiled code explained

**CONFIRMED** — XYUI.dll SetKeyColor at 0x100261C0 walks an array of pointers. It compares a field at object offset 4 with the first argument and stores the second argument at offset 0x2C on a match. The lock protects shared host memory during the update.

```python
# Simplified interpretation of the decompiled loop
for key in keys:
    if key is not None and key.index == requested_index:
        key.color = requested_color
        break
```

SetLightModeColor at 0x1001D3D0 writes the supplied value to every non-null item when its first argument is zero. Otherwise it writes 0xFFFFFF. This constant is compatible with a white RGB representation. The byte order and physical result remain unknown. The method invokes a virtual callback when its state flag is set.

SetLightModeData at 0x10025C00 replaces a host buffer with a copy of the input and records a length divided by item count. SetLightSpeed at 0x10025CD0 maps inputs 0,1,2,3 to 5,4,3,2 and other inputs to 1. ResetAllItemsColor at 0x10025F10 writes the provided value to each item. SetKeyColor itself returns after updating one item. No direct USB write is established in these methods.

## 12. Communication protocol

**CONFIRMED** — DeviceDriver.exe imports HidD_GetAttributes and Windows enumeration functions. At 0x00433E00 it enumerates HID interfaces, parses identity information, opens matching paths and checks HID capabilities. Disassembly of the caps comparison selects usage page 0xFFFF and usage 1. The earlier 0xFF00 interpretation was incorrect. The cached descriptor has separate 0xFF00 input and 0xFF01 feature collections. See the [updated trace](white-investigation.md) for the unresolved handle mapping.

At 0x0041FA90 a function builds a zero-initialized 64-byte buffer beginning with 05, copies up to 63 bytes after it when the third argument is zero, or places the third argument in byte 1 and copies up to 62 bytes after that. It waits on a mutex, calls WriteFile with length 64 and releases the mutex. The decompiler does not show a checked return status. The handle is stored at object offset 8.

```text
Candidate host buffer at 0041FA90
05 | payload (up to 63 bytes), zero padding
05 | argument byte | payload (up to 62 bytes), zero padding
```

**UNVERIFIED** — The 05 byte may be a Windows report ID. The 64-byte write differs from the observed eight-byte Output 7 descriptor. The handle provenance, caller and any driver translation need tracing. This buffer must never be sent to the GM326 on this evidence. Windows WriteFile length is a host API length and does not by itself establish USB packet size. The complete lighting command and checksum are unknown.

## 13. Lighting hardware

**CONFIRMED** — The observed shortcut changes steady multicolour lighting. The vendor UI represents per-key colour and a white constant. **HYPOTHESIS** — Shared UI code may support hardware variants with more colour channels. Fixed-colour LEDs or tied channels could explain the observed rainbow. Readable LED markings, PCB traces and controller datasheets are needed to distinguish these possibilities. Brightness and effects are documented by the manual.

## 14. Firmware and recovery

The [preservation plan](../FIRMWARE.md) records the current evidence. No stock dump or verified recovery procedure exists. The normal descriptors lack a standard DFU interface. A separate boot mode is possible. The layout's firmware filename is a lead only. Establish exact chip identity, memory coverage and recovery before any write.

## 15. Security observations

The host write wrapper bounds its copy to the local buffer. That observation does not establish device-side validation. The feature channel is accessible to privileged local users under the tested permissions. Firmware authentication, update signature verification and memory safety remain unverified. No vulnerability was demonstrated. No fuzzing or exploit attempts were performed.

## 16. Experimental method

Previous passive captures bracketed Fn+Backspace with Shift presses. The owner reported steady multicolour lighting. The one approved Feature 7 read used interface 1 and requested eight bytes. No new active experiment was performed. The binary analysis used local files read as data.

## 17. Results and evidence

[Input hashes](input-sha256.txt) identify the exact files. [Scripts](../analysis/) reproduce the inventory and Ghidra exports. The existing project was preserved. The analysis project was created separately in the workspace. The original vendor files are excluded from this repository.

## 18. Open questions

Which function serializes KeyboardCtrl state? Which handle reaches 0041FA90? Does the filter driver translate reports? Which controller and LED packages are populated? Is a valid factory recovery image available? Does any supported command select white?

## 19. Limitations

Static analysis cannot establish physical LED capabilities. The Windows application and driver were never executed. No verified USB lighting write or reference capture exists. Ghidra's inferred types may require correction. No firmware was extracted.

## 20. Future research

Trace references and callers of 0041FA90 and the virtual callback at offset 0x18 in KeyboardCtrl. Establish model-specific dispatch and exact buffer ownership before proposing any active experiment. Identify board markings from existing photographs or an approved physical inspection. Prefer documented stock HID controls if feasible. A Linux writer remains deferred until the command format and reversible behavior are verified.

## 21. Reproduction

On Arch, use local copies of the vendor files. From the repository root set the app path to the extracted installer directory.

```sh
python analysis/inventory.py "$HOME/gm326-analysis/installer/app"
objdump -p "$HOME/gm326-analysis/installer/app/XYUI.dll"
```

The analysis used Ghidra 12.2, binutils 2.47 and Python 3.14. Import XYUI.dll into a new Ghidra project and run Lighting.java with an output file argument. Run Transport.java on each PE to find direct references to selected Windows I/O imports. The scripts require Ghidra's Java environment. Compare addresses to the preferred image base. The local headless run used:

```sh
ghidra-analyzeHeadless PROJECT_DIR GM326 -import APP_DIR/XYUI.dll -scriptPath analysis -postScript Lighting.java OUTPUT_FILE
ghidra-analyzeHeadless PROJECT_DIR GM326 -process XYUI.dll -noanalysis -scriptPath analysis -postScript Transport.java OUTPUT_FILE
```

Replace the uppercase paths with local paths. Repeat the import with DeviceDriver.exe and Transport.java for the write wrapper. Inspect references in Ghidra's Listing view to continue the call graph. [Ghidra documentation](https://ghidra-sre.org/) · [Linux HID transport](https://docs.kernel.org/hid/hidraw.html) · [USB DFU specification](https://www.usb.org/sites/default/files/DFU_1.1.pdf)

## Phase 2 · updated findings

The [white investigation](white-investigation.md) traces stored key colours through both the edit and apply paths. **CONFIRMED** the inspected apply loop reduces key_rgb to a signed positive flag. White and red therefore produce the same flag. The [lighting trace](lighting-trace.md) documents the mode fields, host buffer sizes and separate macro IOCTL path.

**UNVERIFIED** the actual USB mapping, firmware colour support, LED circuitry and static white. No USB writes, Windows execution, firmware changes or hardware modifications were performed. The proposed passive observation requires approval because the built-in shortcut changes the effect.

## Investigation redirection

The [warm-white follow-up](investigation-redirection.md) audits capture coverage, adds the Windows filter and frame-data findings, and documents the tested read-only Linux discovery utility. The USB colour encoding and physical warm-white capability remain unverified.
