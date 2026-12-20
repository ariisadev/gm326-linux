# NEWMEN GM326 on Arch Linux

[Educational technical research report](docs/research-report.md) · [Analysis scripts](analysis/)
To the friends who got invited This is just a cool reverse engineering project im working on right now, trying to figure out how the Newmen GM326 works and trying to code software to control it

[Stock firmware preservation and recovery plan](FIRMWARE.md) · [Route to static white](docs/white-investigation.md)

## What the lighting controls do

| Built-in control | Evidence for this model |
| --- | --- |
| Fn+Backspace | The manual describes steady mode. The tested board remained multicolour. The later brightness observation was visual only. |
| Fn+backslash | The manual describes cycling through 20 effects. |
| Fn+Up / Down | The manual lists five brightness levels. |
| Fn+Left / Right | Changes the effect direction according to the manual. |
| Fn+minus / equals | Changes effect speed across five levels in the English manual (legends vary by layout). |
| Fn+X | The documented backlight toggle. |

NEWMEN's regional product page specifies six colours and 20 effects. Neither that count nor the number of effects establishes independent colour channels at a key. The manual also describes a factory reset, which is unnecessary for these observations. [GM326 product specifications](https://newmen.vn/san-pham/ban-phim-co-newmen-gm326/) · [GM326 manual, English function table](https://device.report/m/4b2a07e0643484f2c1a40afee533fc76a00e8e07d996151eb8158e0c95f56df2_optim.pdf)

| Possible source of the limit | What would distinguish it |
| --- | --- |
| LED package | A single fixed-colour emitter behind each coloured key would rule out software-selected white at those keys. A repeatable hue change at the same isolated emitter would rule out that simple explanation. Existing observations track brightness in steady mode. |
| Wiring | Even a multicolour package can have channels tied together or controlled by row. Identifying the LED part and following its channel connections to the driver would distinguish these cases. |
| Controller or external driver | A readable chip marking, matching datasheet and board routing would establish what channels the board can drive. The USB vendor ID identifies a registrant only. |
| Firmware | The preset works with ordinary keyboard input traffic alone in the measured window. The available presets do not establish the full capabilities of the populated hardware. |
| Host protocol | The HID descriptor exposes a vendor channel. Neither its purpose nor a colour field has been established. A verified GM326-specific software operation or reference transfer correlated with a visible result would provide evidence. |

## HID transport on the connected unit

The [cached USB and HID descriptors](descriptor-snapshot.txt) came directly from Linux sysfs on Arch Linux, kernel 7.3.9-arch1-1. The board identified as `1a2c:9d01`, product string `USB Gaming Keyboard`, USB 1.10, device revision 1.16, low speed **1.5 Mbit/s**. The host USB ID database labels VID 1a2c China Resource Semico Co., Ltd. The keyboard was at port 3-4, bus 3, address 4. Both interfaces bound to hid-generic. Addresses and hidraw names can change.

| Interface | Type and report ID | Payload bytes, excluding any ID | Meaning in descriptor |
| --- | --- | ---: | --- |
| 0 | Input, unnumbered | 8 | Boot keyboard, modifiers, reserved byte, six key slots |
| 0 | Output, unnumbered | 1 | Five standard lock/indicator usages plus padding |
| 1 | Input 1 | 2 | Consumer control |
| 1 | Input 2 | 1 | System controls and padding |
| 1 | Input 3 | 1 | Vendor page 0xFF00, usages 0xF1–0xF8 |
| 1 | Input 4, 5, 6 | 7 each | Additional keyboard inputs |
| 1 | Feature 7 | 7 | Vendor page 0xFF01, application usage 1, field usage 3 |
| 1 | Output 7 | 7 | Same page and collection, field usage 4 |

Interfaces 0 and 1 advertise interrupt IN endpoints 0x81 and 0x82 respectively, each with an eight-byte maximum packet and descriptor interval of 10 ms. Interface 1 declares boot subclass and mouse protocol in its USB interface descriptor, although its HID collections contain keyboard, consumer, system and vendor data. The HID report descriptor determines the field map above. There is no interrupt OUT endpoint. Standard HID host writes would use the control endpoint. Report 7 occupies eight bytes including its ID. The data format, configuration commands and persistence remain unknown. [Linux hidraw transport documentation](https://docs.kernel.org/hid/hidraw.html)

## Two passive captures

The [target-filtered events](usbmon-samples.tsv) preserve the operator's pasted usbmon timestamps, submission/completion order, pipe, status, length and bytes. The table omits the kernel URB pointer. Both trials took place after enumeration.

| Trial | Completed input reports on endpoint 0x81 | Interpretation |
| --- | --- | --- |
| Left Shift baseline | Nine. Initial all-zero state, then four press/release pairs. | Press was `02 00 00 00 00 00 00 00`; release was eight zero bytes. This interface has no report ID. |
| Left Shift, Fn+Backspace, Left Shift | Six. A Shift press/release pair, two extra all-zero reports, then the second Shift pair. | No Backspace keycode, endpoint 0x82 event or control transfer appeared in the supplied lines. The owner observed steady multicolour lighting. The two middle reports alone cannot identify individual Fn transitions. |

All recorded events used pipe `Ii:3:004:1` (interrupt IN, bus 3, device 4, endpoint 1). A completion (`C`) carried eight bytes with status 0. A submission (`S`) queued the next input read, with the usual in-progress status −115 and no payload. It sent no lighting data. The samples support onboard handling of this shortcut. Host-controlled features would require separate evidence. Device enumeration and report 7 traffic were outside these observations. [Linux usbmon format](https://docs.kernel.org/usb/usbmon.html)

### Reproduce one experiment at a time

From this repository on Linux, run the following to find the connected target and print kernel-cached descriptors. This stage requires only Python 3 and readable sysfs files.

```sh
python gm326_observe.py
```

Compare the two descriptor byte strings to the saved snapshot. The updated observer suppresses ordinary input by default. For an approved passive input baseline, run the command below after usbmon and debugfs are available. When authentication finishes, tap and release Left Shift. Avoid other typing or reconnecting devices during the eight seconds. The helper resolves the current bus/address, elevates only the timed reader, filters the bus stream in memory, and prints matching events. Keyboard payloads can reveal what was typed. Inspect any trace before sharing it.

```sh
python gm326_observe.py --capture --include-input
```

Look for a press and a release on interrupt IN. For a separate lighting trial, repeat the same command with one Shift tap on either side of Fn+Backspace. Record the visible outcome separately. The shortcut can leave the light in its selected state. An empty trace provides no evidence about lighting.

On the test host, usbmon was loaded, the bus-3 binary monitor and both target hidraw nodes were root-owned mode 0600, and the normal account lacked permission to execute dumpcap. The operator verified the debugfs text path via sudo. TShark 5.0.1 exposes USB bus, address, pipe, setup request and HID data fields. For a future binary capture with suitable capture privileges, use interface usbmonN for bus N, then apply a Wireshark display filter such as `usb.bus_id == 3 && usb.device_address == 4` using the current numbers. A display filter does not restrict what is saved in a bus-wide pcap. The TSV here is a text-monitor export. Wireshark dissection of a GM326 pcap remains untested.

## Linux discovery and warm-white investigation

Run `python gm326_linux.py` to list cached interface and descriptor identities. Run `python gm326_linux.py --color '#FFFFDD'` for the offline UI colour value. Neither command writes to the keyboard. The observer now decodes HID setup requests and follows the original port across address changes, with possible gaps during enumeration. See the [warm-white report](docs/investigation-redirection.md) for limitations and the Windows filter trace. Run tests with `python -m unittest discover -s tests -v`.

## One approved Feature 7 read

After the passive trials, the operator approved and ran one read on Arch Linux x86-64. The [single-read utility](gm326_feature_read.py) matched the VID/PID, interface number and SHA-256 of the live report descriptor, opened the matching hidraw node read-only, and checked its identity again. It issued HIDIOCGFEATURE(8) once and used the returned byte count. The corresponding HID class request is GET_REPORT on endpoint 0, device-to-host: bmRequestType 0xA1, bRequest 0x01, wValue 0x0307, wIndex 0x0001, wLength 8. These are the expected setup fields inferred from the call. The operator recorded the hidraw result, without a simultaneous bus capture.

```text
/dev/hidraw3  1a2c:9d01  interface 1  Feature 7  requested length 8
Returned 8 bytes: 07 01 16 00 00 00 00 00
```

Byte 0 is the ID. The seven payload bytes were `01 16 00 00 00 00 00`. The first pair matches the high and low bytes of the *numeric* USB device revision 0x0116. The USB descriptor itself stores that value little-endian as `16 01`. A firmware version field is one possible interpretation. One read from one unit supplies no field semantics. There is no verified association with brightness, colour or an effect number.

Run `python -I gm326_feature_read.py` for identification alone. The operator used `sudo /usr/bin/python -I gm326_feature_read.py --read-once` for the one approved transaction. It sends no output report. A separate run would be a new active experiment.

## Existing software and security evidence

- The OpenRGB 1.1 device CSV had no match for GM326, NEWMEN, 1A2C or 9D01. Some catalog entries omit IDs. [OpenRGB device data](https://openrgb.org/data/supported_devices_1.1.csv)
- The OpenKey model guide had no GM326 entry. Its SEMICO lighting adapter targets the AJAZZ AK992. Neither a chipset family nor a similar report length verifies command compatibility. [OpenKey model guide](https://github.com/BakulBd/OpenKey/blob/main/docs/MODEL_GUIDE.md) · [OpenKey protocol credits](https://github.com/BakulBd/OpenKey/blob/main/THIRD_PARTY.md)
- The official QMK list had no keyboard path containing GM326 or NEWMEN among 3,766 entries checked. The VIA supported list had no GM326 entry. The stock descriptor also differs from QMK's default Raw HID page 0xFF60, usage 0x61 and 32-byte report format. [QMK keyboard list](https://api.qmk.fm/v1/keyboards) · [QMK Raw HID](https://docs.qmk.fm/features/rawhid) · [VIA keyboards](https://www.caniusevia.com/docs/supported_keyboards/)
- Independent host inventories also list 1a2c:9d01 under the generic USB product name. They supply no verified retail-model mapping or shared command set. [Example USB inventory](https://forums.linuxmint.com/viewtopic.php?p=2639396)
- NEWMEN's public download index lists GM326 dated 2024-04-30. Both manufacturer hostnames tried from Arch failed certificate verification due to expiry. No package was retrieved or executed. With an authenticated copy, the next software step is to inspect its package metadata, model or layout profiles, and HID report construction offline on Arch. A UI colour picker in a multi-model application would need a demonstrated link to the GM326 profile. [Manufacturer download index](https://www.newmen.com.cn/download-en.php?cid=95)
- The checked host permissions restrict direct hidraw access. The descriptors and normal input captures supply no evidence of a firmware vulnerability. Input validation, update integrity and command authorization remain unknown. The observed TLS failure concerns software distribution and does not establish a keyboard firmware defect.

## Next evidence

Compare one physical key across two or three documented effects, noting separately whether its hue changes or it only dims. Keep neighbouring light spill out of the observation if possible. Returning to steady mode alone only tests that mode. A clear photograph of the populated PCB showing revision, LED footprint and chip markings would help distinguish hardware explanations if one already exists for the same revision.

A published GM326 teardown shows the underside of a red PCB around 2:13 and 3:35. The inspected frames do not resolve a chip marking or LED channel routing. The revision of that board is unknown. [GM326 disassembly at 2:13](https://www.youtube.com/watch?v=UicpMFk8rUM&t=133s)

A Linux configuration writer depends on a verified command and observable effect. An authenticated copy of the manufacturer’s package or a detailed same-revision board photograph would advance the investigation without another device request.
