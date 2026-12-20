# GM326 firmware preservation and recovery

**Stock firmware backup unavailable. Recovery unverified.** The working GM326 is the reference unit. Keep it on stock firmware while identifying the controller and a supported way to read or restore it. A binary becomes a rollback point only when its coverage and a compatible restore path are established.

## Evidence from the working unit

| Item | Finding |
| --- | --- |
| Identity | NEWMEN GM326, USB VID:PID `1a2c:9d01`, USB device revision `0x0116`. The Semico vendor ID does not identify a specific chip or PCB revision. |
| Runtime USB | The cached device descriptor declares one configuration. Its two interfaces are class/subclass/protocol `03/01/01` and `03/01/02`, both HID. Standard runtime DFU uses `FE/01/01`, which is absent. A separate boot mode or an updater using vendor HID remains possible. |
| Feature 7 | One approved read returned `07 01 16 00 00 00 00 00`. It establishes that the report responds. There is no evidence that the payload contains flash data or selects a boot mode. |
| Board and memory | No readable markings from a verified matching PCB. MCU, firmware storage, memory map, programming pads and electrical levels are unknown. |
| Vendor recovery | The English download index lists GM326 dated 2024-04-30 and explicitly labels firmware downloads for some other models. The GM326 entry gives no package type, revision or recovery procedure. The Chinese gaming-keyboard index checked has no GM326 firmware listing. Earlier Arch retrieval failed TLS certificate verification. No authenticated GM326 package is available in this workspace. |
| Factory reset | The GM326 manual describes holding Fn+Space to restore factory settings. It supplies no bootloader entry or firmware repair procedure. |

The current kernel-cached USB and HID descriptor snapshot matched the saved one byte for byte. Parsing the full configuration yielded only the two interfaces above. No new HID report was sent for this check. [Descriptor snapshot](descriptor-snapshot.txt) · [Feature 7 result](README.md#one-approved-feature-7-read) · [USB-IF DFU specification](https://www.usb.org/sites/default/files/DFU_1.1.pdf#page=12) · [English downloads](https://www.newmen.com.cn/download-en.php?cid=95) · [Chinese gaming-keyboard downloads](https://www.newmen.com.cn/download.php?cid=92) · [GM326 manual](https://device.report/m/4b2a07e0643484f2c1a40afee533fc76a00e8e07d996151eb8158e0c95f56df2_optim.pdf)

To reproduce the first check on Arch, run:

```sh
python gm326_observe.py
```

Compare the `usb_descriptors` and HID report bytes against the snapshot. Bus and device addresses may change. The helper uses sysfs cached copies for this command and requires no capture or device-node access.

## Order of work

| Priority | Investigation | Dependency and expected evidence | Risk |
| --- | --- | --- | --- |
| 1 | Identify the hardware and obtain vendor recovery materials in parallel. | Clear photographs of both sides of the matching PCB showing revision, chip top markings, nearby pads and LED footprints. Match markings and package to manufacturer datasheets. Obtain an authenticated exact-revision updater or recovery package and its instructions. | Low for existing photos and offline files. Opening a working keyboard introduces mechanical risk. |
| 2 | Determine how stock firmware can be read. | Confirm from the hardware and vendor materials whether the program lives in MCU flash or another device, and whether a documented readback command is available. If an authenticated updater is obtained, inventory its payload, supported hardware revisions and transport offline on Arch before attaching the keyboard to it. | Low for offline inspection. Live access depends on documented behavior and verified electrical levels. |
| 3 | Preserve all readable stock regions. | For the identified storage, use a supported, read-only path. Prefer documented vendor export if it covers the necessary regions. Select a programmer only after identifying the chip, voltage, connections and behavior on attach. | An in-circuit programmer can drive shared lines or back-power the board. A supported read-only operation and verified wiring matter independently. |
| 4 | Establish recovery before considering replacement. | Identify how recovery starts when the main application cannot run, which regions it can restore, and how bootloader and unit-specific data survive. Verify entry and exit without writing where documented. Prove restoration on a spare of the same revision if available, then check USB enumeration, ordinary keys, media controls, lighting and settings retention. If there is no supported dump, investigate a verified exact-revision factory image and recovery procedure. | Entering boot mode can interrupt keyboard input. A restore writes flash and needs explicit approval. |
| 5 | Implement the supported Linux controls. | Prefer stock HID support once a model-specific command and its effect are verified. Test static white against actual LED channel wiring. Consider replacement only with a documented hardware map and a usable rollback path. | Replacement can disable input, lose factory data or remove the original recovery path. |

The first evidence gap is the PCB revision and controller marking. No pinout or programming interface is established for this unit. Candidate access paths such as USB boot mode, MCU programming pads, and an external memory device depend on what the hardware and documentation show. If the supported tool reports that readback is protected or unavailable, stop there and pursue the vendor recovery path. Treat a tool's “unlock”, “unprotect”, or automatic recovery options as potentially erase-capable until the exact controller documentation establishes their behavior.

## What qualifies as a backup

1. Record the board revision and exact MCU and memory part numbers. Record the acquisition tool and version, storage region, start address, byte length and any read errors. Keep the untouched raw files.
2. Acquire each readable static region twice in independent sessions before any erase or write. Compare byte for byte with `cmp` and record SHA-256 for each retained file. Check lengths against the identified memory map and investigate all-zero or all-ones images and any disagreements. Matching hashes establish consistency of the reads. The memory map and tool status establish coverage.
3. Account individually for the application, bootloader or factory ROM, configuration or calibration storage, and option bytes or fuses if present. Mark each region read and verified, excluded from the planned write, or unavailable. A vendor package may be a valid recovery input with less coverage than a dump, provided the documented procedure restores what will be changed and preserves what it omits.
4. Save the raw data and verification notes together in two independent locations. Publish method, coverage, and hashes. Check redistribution rights and unit-specific contents before publishing any stock image.
5. Before any irreversible step, record the exact command, tool, target and write ranges, the verified backup or vendor recovery artifact, and the recovery steps. The GM326 currently lacks the evidence needed to authorize such a step.

## Questions for vendor documentation

For GM326 with VID:PID `1a2c:9d01` and USB revision `0x0116`, which PCB revisions match the download dated 2024-04-30? Is there a revision-specific stock firmware image or a supported export from a working unit? If the application does not enumerate, what is the documented recovery entry, and can it restore the board while preserving its bootloader and factory data?

The current security evidence covers normal HID behavior and the previous distribution TLS error. Read protection, update authenticity and firmware validation remain unverified. No bootloader entry, electrical probe, dump, erase or flash was attempted in this phase.
