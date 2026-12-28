# Tuya Scene Switch TS004F driver

The recommended way to install the driver is Hubitat Package Manager ([HPM](https://community.hubitat.com/t/beta-hubitat-package-manager/38016)). Search for "Tuya Scene Switch TS004F" or by tag "Zigbee".
 Driver code is availabe in Github: https://raw.githubusercontent.com/kkossev/Hubitat/development/Drivers/Tuya%20TS004F/TS004F.groovy
 
 **Important**: Due to the Tuya specific initialization that these devices require, these scene switches must be obligatory re-paired to HE hub in order to work properly.
 
------------------------
<!-- BEGIN SUPPORTED-MODELS (generated from DEVICES.md - edit DEVICES.md, then run /update-readme-devices render) -->
## Supported models

"Not tested" marks manufacturers that were added to the driver but not confirmed to work yet.

|  Device |  Links |
|---|---|
| Tuya Scene/Dimmer Switch TS004F <br> ![image](https://user-images.githubusercontent.com/6189950/154431871-34bc7f0c-795d-48b6-a7b6-3bcb7e492e0c.png) | Model: TS004F<br>Manufacturer: _TZ3000_xabckq1v<br>Brands: Zemismart, Yagusmart, Moes and many others.<br><br>Features: 4 buttons: push, double-tap, hold<br>Power supply: battery<br><br>Moes: [(link)](https://www.moeshouse.com/collections/special-offer-1/products/1-4-gang-tuya-zigbee-wireless-12-scene-switch-mechanical-push-button-controller-battery-powered-smart-home-automation-scenario-switch-for-tuya-smart-devices?variant=32686456963153)<br>Amazon.de: [(link)](https://www.amazon.de/-/en/Wireless-Switches-Controller-Automation-Scenarios/dp/B091HPX159)<br>Amazon.co.uk: [(link)](https://www.amazon.co.uk/gp/product/B08J3TMGJH)<br>AliExpress: [(link)](https://s.click.aliexpress.com/e/_c37P4wku)<br>AliExpress: [(link)](https://www.aliexpress.com/item/1005001639819248.html) |
| Tuya Remote Control TS004F (YSR-MINI-Z) <br> ![image](https://user-images.githubusercontent.com/6189950/155196487-0ff66665-510b-4fe7-984b-a21910dea4aa.png) | Model: TS004F<br>Manufacturer: _TZ3000_pcqjmcud<br><br>Features: 4 buttons: push, double-tap, hold<br>Power supply: battery<br><br>Amazon.com: [(link)](https://www.amazon.com/Wireless-Portable-Required-Automation-Scenario/dp/B093SLYJSV)<br>Amazon.de (model TS0044): [(link)](https://www.amazon.de/-/en/Wireless-Portable-Required-Automation-Scenario/dp/B098L5XSD6)<br>AliExpress: [(link)](https://www.aliexpress.com/item/1005003247101921.html) |
| Tuya ZigBee Smart Knob <br> ![image](https://user-images.githubusercontent.com/6189950/164965971-970bbe7a-eda6-4f22-a66d-ebc7562cdd8e.png) | Model: TS004F<br>Manufacturer: _TZ3000_4fjiwweb _TZ3000_abrsvsou _TZ3000_gwkzibhs<br>Not tested: _TZ3000_uri7ongn _TZ3000_ixla93vd _TZ3000_qja6nq5z _TZ3000_csflgqj2<br><br>Features: 3 buttons: knob press, rotate left, rotate right<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005009944918471.html)<br>AliExpress: [(link)](https://www.aliexpress.com/item/1005003376291224.html)<br>AliExpress: [(link)](https://www.aliexpress.com/item/1005007549384535.html) |
| MOES Smart Button (ZT-SY-SR-MS) <br> ![image](https://www.zigbee2mqtt.io/images/devices/ERS-10TZBVB-AA.png) | Model: TS004F<br>Manufacturer: _TZ3000_ja5osu5g<br><br>Features: 1 button: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005005805357128.html)<br>Moes: [(link)](https://moeshouse.com/products/waterproof-zigbee-scene-switch) |
| LIDL Smart Button SSBM A1 <br> ![image](https://www.zigbee2mqtt.io/images/devices/HG08164.png) | Model: TS004F<br>Manufacturer: _TZ3000_rco1yzb1<br><br>Features: 1 button<br>Power supply: battery |
| Candeo remote <br> ![image](https://zigbee.blakadder.com/assets/images/devices/Candeo_CMM-1.webp) | Model: TS0044<br>Manufacturer: _TZ3000_b3mgfu0d _TZ3000_czuyt8lz<br><br>Features: 4 buttons: push, double-tap, hold<br>Power supply: USB (DC)<br><br>Candeo: [(link)](https://candeo.io/store/candeo-modmote-zigbee-scene-switch/)<br>Amazon.co.uk: [(link)](https://www.amazon.co.uk/dp/B09SNCMW8Z) |
| Tuya 1 button switch <br> ![image](https://www.zigbee2mqtt.io/images/devices/IH-K663.png) | Model: TS0041<br>Manufacturer: _TZ3400_keyjqthh _TZ3400_tk3s5tyg _TZ3000_tk3s5tyg _TZ3000_peszejy7 _TYZB02_key8kk7r _TZ3000_fa9mlvja _TZ3000_s0i14ubi _TZ3000_mrpevh8p _TZ3000_rsqqkdxv _TZ3000_8rppvwda<br>Not tested: _TZ3000_xrqsdxq6 _TZ3000_adkvzooy<br>Not every model supports double-tap.<br><br>Features: 1 button: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005005526084442.html)<br>AliExpress: [(link)](https://www.aliexpress.com/item/1005005941325665.html)<br>Amazon.com: [(link)](https://www.amazon.com/dp/B0FSKB62BV) |
| Tuya 2 button scene switch <br> ![image](https://www.zigbee2mqtt.io/images/devices/TS0042.png) | Model: TS0042<br>Manufacturer: _TZ3000_tzvbimpq _TYZB02_key8kk7r<br>Not tested: _TZ3000_t8hzpgnd _TYZB02_keyjhapk _TZ3400_keyjhapk _TZ3000_dfgbtub0 _TZ3000_h1c2eamp _TZ3000_owgcnkrh _TZ3000_fkvaniuu<br><br>Features: 2 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://s.click.aliexpress.com/e/_c3qm1J4k) |
| LoraTap 3 button remote <br> ![image](https://www.zigbee2mqtt.io/images/devices/SS600ZB.png) | Model: TS0043<br>Manufacturer: _TZ3000_famkxci2<br><br>Features: 3 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://s.click.aliexpress.com/e/_c3pewBWu) |
| Lonsonho 3 button switch <br> ![image](https://zigbee.blakadder.com/assets/images/devices/Lerlink_ZBWS03.webp) | Model: TS0043<br>Not tested: _TZ3000_a7ouggvs<br><br>Features: 3 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005002235870518.html) |
| Tuya 3 button scene switch <br> ![image](https://www.zigbee2mqtt.io/images/devices/TS0043.png) | Model: TS0043<br>Manufacturer: _TZ3000_w8jwkczz _TYZB02_key8kk7r _TZ3000_bi6lpsew<br>Not tested: _TZ3000_gbm10jnj _TZ3000_qzjcsmar _TZ3000_imnwsek2 _TZ3000_rrjr1q0u _TZ3000_w4thianr<br><br>Features: 3 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://s.click.aliexpress.com/e/_c4VzSZmo) |
| Zemismart 4 button remote (ESW-0ZAA-EU) <br> ![image](https://zigbee.blakadder.com/assets/images/devices/Eardatek_ESW-0ZAA-EU.webp) | Model: TS0044<br>Manufacturer: _TZ3000_vp6clf9d<br><br>Features: 4 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/4001365407192.html) |
| MOES 4 button remote <br> ![image](https://zigbee.blakadder.com/assets/images/devices/Moes_ZS-SR4-2169.webp) | Model: TS0044<br>Manufacturer: _TZ3000_mh9px7cq _TZ3000_abci1hiu<br><br>Features: 4 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005002361249256.html)<br>Moes: [(link)](https://www.moeshouse.com/products/tuya-smart-life-zigbee-smart-home-wireless-switch-4-gang-remote-point-to-point-control) |
| MOES ZT-SR-EU4 Star Ring 4 gang scene switch <br> ![image](https://www.zigbee2mqtt.io/images/devices/ZT-SR-EU4.png) | Model: TS0044<br>Not tested: _TZ3000_a4xycprs<br><br>Features: 4 buttons: push, double-tap, hold<br>Power supply: battery<br><br>Amazon.co.uk: [(link)](https://www.amazon.co.uk/dp/B0BYYGM9CF) |
| MOES XH-SY-04Z 4 button portable remote <br> ![image](https://www.zigbee2mqtt.io/images/devices/XH-SY-04Z.png) | Model: TS0044<br>Not tested: _TZ3000_kfu8zapd<br><br>Features: 4 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005007757166510.html) |
| HOBEIAN ZG-101ZS Star Ring 4 gang scene switch <br> ![image](https://www.zigbee2mqtt.io/images/devices/ZG-101ZS.png) | Model: TS0044<br>Manufacturer: _TZ3000_bgtzm4ny<br><br>Features: 4 buttons: push, double-tap, hold<br>Power supply: battery |
| LoraTap SS6400ZB 4 button portable remote <br> ![image](https://www.zigbee2mqtt.io/images/devices/SS6400ZB.png) | Model: TS0044<br>Not tested: _TZ3000_ee8nrt2l<br><br>Features: 4 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://s.click.aliexpress.com/e/_c3ae44q4)<br>LoraTap: [(link)](https://loratap.com/products/ss6400zb-v2) |
| Tuya 4 button scene switch <br> ![image](https://www.zigbee2mqtt.io/images/devices/TS0044.png) | Model: TS0044<br>Manufacturer: _TZ3000_ufhtxr59 _TZ3000_wkai4ga5 _TZ3000_5tqxpine<br>Not tested: _TZ3000_dku2cfsc _TYZB01_cnlmkhbk _TZ3000_u3nv1jwk _TZ3000_dziaict4 _TZ3000_j61x9rxn<br><br>Features: 4 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005001471055202.html)<br>AliExpress: [(link)](https://www.aliexpress.com/item/1005004857510153.html) |
| LoraTap 6 button scene switch <br> ![image](https://www.zigbee2mqtt.io/images/devices/SS9600ZB.png) | Model: TS0046, TS0601<br>Manufacturer: _TZ3000_iszegwpd _TZE200_2m38mh6k<br><br>Features: 6 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://s.click.aliexpress.com/e/_c4CaVtIC)<br>LoraTap: [(link)](https://loratap.com/products/ss9600zb) |
| Tuya 6 button scene switch <br> ![image](https://www.zigbee2mqtt.io/images/devices/ZM-RM02.png) | Model: TS0601<br>Not tested: _TZE200_zqtiam4u<br><br>Features: 6 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005002616816639.html) |
| Tuya 2 button switch TS0021 <br> ![image](https://www.zigbee2mqtt.io/images/devices/LKWSZ211.png) | Model: TS0021<br>Manufacturer: _TZ3210_3ulg9kpo<br><br>Features: 2 buttons: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005006126584104.html) |
| Tuya 4 button security remote (arm, disarm, home, SOS) <br> ![image](https://zigbee.blakadder.com/assets/images/devices/Smart9_S9ZGBRC01.webp) | Model: TS0215<br>Manufacturer: _TYZB01_qm6djpta _TZ3000_fsiepnrh _TZ3000_p6ju8myv<br><br>Features: 4 buttons: push<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/4001062612446.html) |
| Tuya / Nedis 4 button security key fob <br> ![image](https://www.zigbee2mqtt.io/images/devices/TS0215A_remote.png) | Model: TS0215A<br>Manufacturer: _TZ3000_fsiepnrh _TZ3000_ug1vtuzn _TZ3000_0zrccfgx _TZ3000_p6ju8myv<br><br>Features: 4 buttons: push<br>Power supply: battery<br><br>Amazon.de: [(link)](https://www.amazon.de/dp/B087QSD3VC)<br>Amazon.de: [(link)](https://www.amazon.de/dp/B08HZGGC7N) |
| iAlarm (Meian) SOS button | Model: TS0215A<br>Manufacturer: _TZ3000_pkfazisv<br><br>Features: 1 button: push<br>Power supply: battery<br><br>Amazon.com: [(link)](https://www.amazon.com/dp/B0BYD3MJ4G)<br>AliExpress: [(link)](https://www.aliexpress.com/item/1005004870863023.html) |
| Tuya SOS button <br> ![image](https://www.zigbee2mqtt.io/images/devices/TS0215A_sos.png) | Model: TS0215A<br>Manufacturer: _TZ3000_4fsgukof _TZ3000_wr2ucaj9 _TZ3000_zsh6uat3 _TZ3000_tj4pwzzm _TZ3000_2izubafb _TZ3000_0dumfk2z _TZ3000_ssp0maqm _TZ3000_p3fph1go<br><br>Features: 1 button: push<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005004198981729.html)<br>Amazon.de: [(link)](https://www.amazon.de/dp/B08HZG4Y2K) |
| IMOU emergency button ZE2-EN | Model: ZE2-EN<br>Manufacturer: MultIR<br><br>Features: 1 button: push, double-tap, hold<br>Power supply: battery |
| Tuya SOS button TS0601 <br> ![image](https://www.zigbee2mqtt.io/images/devices/ZG-101Z.png) <br><br>**NOT WORKING:** the device pairs, but does not send usable button events. | Model: TS0601<br>Manufacturer: _TZE200_nojsjtj2<br><br>Features: 1 button<br>Power supply: battery |
| icasa 8 button scene switch <br> ![image](https://www.zigbee2mqtt.io/images/devices/ICZB-KPD18S.png) | Model: ICZB-KPD18S<br>Manufacturer: icasa<br><br>Features: 8 buttons: push, hold, release<br>Power supply: battery<br><br>Amazon.de: [(link)](https://www.amazon.de/dp/B07L2SLY29) |
| Konke button <br> ![image](https://www.zigbee2mqtt.io/images/devices/2AJZ4KPKEY.png) | Model: 3AFE280100510001, 3AFE170100510001<br>Manufacturer: Konke<br><br>Features: 1 button: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/33015636907.html) |
| SONOFF SNZB-01 <br> ![image](https://www.zigbee2mqtt.io/images/devices/SNZB-01.png) | Model: WB01, WB-01<br>Manufacturer: eWeLink<br><br>Features: 1 button: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005001275204366.html)<br>ITEAD: [(link)](https://itead.cc/product/sonoff-snzb-01-zigbee-wireless-switch/) |
| SONOFF SNZB-01P <br> ![image](https://www.zigbee2mqtt.io/images/devices/SNZB-01P.png) | Model: SNZB-01P<br>Manufacturer: eWeLink<br><br>Features: 1 button: push, double-tap, hold<br>Power supply: battery<br><br>AliExpress: [(link)](https://www.aliexpress.com/item/1005006704999052.html)<br>SONOFF: [(link)](https://sonoff.tech/products/sonoff-zigbee-wireless-switch-snzb-01p) |
| IKEA TRADFRI Shortcut Button E1812 <br> ![image](https://www.zigbee2mqtt.io/images/devices/E1812.png) | Model: TRADFRI SHORTCUT Button<br>Manufacturer: IKEA of Sweden<br><br>Features: 1 button: push, hold, release<br>Power supply: battery |
| OSRAM Lightify Switch Mini <br> ![image](https://www.zigbee2mqtt.io/images/devices/AC0251100NJ-AC0251600NJ-AC0251700NJ.png) | Model: Lightify Switch Mini<br>Manufacturer: OSRAM<br>Pair it with the Hubitat inbuilt driver first, then select this driver manually.<br><br>Features: 3 buttons: push, hold, release<br>Power supply: battery<br><br>Amazon.de: [(link)](https://www.amazon.de/OSRAM-Smart-Switch-Light-Integriert/dp/B077VNS235) |
| SiHAS switches (2 to 6 gang) <br> ![image](https://www.zigbee2mqtt.io/images/devices/SBM300Z4.png) | Model: SBM300Z2, SBM300Z3, SBM300Z4, SBM300Z5, SBM300Z6, ISM300Z3<br>Manufacturer: ShinaSystem<br>Recognized by the driver, but button events are not verified.<br><br>Features: 2 to 6 gang, depending on the model<br><br>SiHAS: [(link)](https://sihas.shop/untitled-42) |
| Third Reality Smart Scene Button S3 <br> ![image](https://www.zigbee2mqtt.io/images/devices/3RSB01085Z.png) | Model: 3RSB01085Z<br>Manufacturer: Third Reality, Inc<br><br>Features: 3 buttons: push, double-tap, hold, release<br>Power supply: battery |
| Third Reality Smart Button <br> ![image](https://www.zigbee2mqtt.io/images/devices/3RSB22BZ.png) | Model: 3RSB22BZ<br>Not tested: Third Reality, Inc<br><br>Features: 1 button: push, double-tap, hold, release<br>Power supply: battery<br><br>Amazon.com: [(link)](https://www.amazon.com/dp/B09ZQGZX3G) |
<!-- END SUPPORTED-MODELS -->

---------------------------
## Compatibility
* TS004F models
* TS0044 models (Moes Remote)
* TS0044 models (it is recommended to use the HE inbuilt 'Tuya Scene Switch' driver)
* TS0041, TS0042, TS0043, TS0046, TS0021, TS0215, TS0215A and TS0601 models listed above
* Non-Tuya devices: icasa, IKEA, IMOU, Konke, OSRAM, SiHAS, SONOFF and Third Reality

**Note**: due to non-standard Tuya implementation of the dimming functinality that is incompatible with HE, only the 'Scene Control' mode is supported in Hubitat!


-------------------------

## Features
* Single, Double, Hold keypress events, and Release events on the devices that support them
* Virtual button presses (push, doubleTap, hold and release commands) from the device page, dashboards and rules
* Reverse Buttons ordering option
* Battery reporting, with a configurable reporting interval (advanced option, not available for all devices)
* `healthStatus` attribute (online / offline)
* `powerSource` attribute
* `lastPushed` attribute: the date and time of the last button event
* `lastPhysicalButtonPushed` attribute: the number of the last button used on the device itself (pushed, double-tapped, held or released). Virtual presses from the device page, dashboards or rules do not change it, unlike the `lastPushed` timestamp, which is updated by both.
* Force debounce advanced option (on by default): ignores repeated presses of the same button within 1.2 seconds
* Respond to ZDO requests advanced option (off by default): may help with pairing issues
* Info and Debug logging preferencies; debug logging turns off automatically 24 hours after the preferences are saved

-------------------------

## REVISIONS HISTORY:
* ver. 1.0.0 2021-05-08  - SmartThings version 
* ver. 2.0.0 2021-10-03  - First version for Hubitat in 'Scene Control'mode - AFTER PAIRING FIRST to Tuya Zigbee gateway!
* ver. 2.1.0 2021-10-20  - typos fixed; button wrong event names bug fixed; extended debug logging; added experimental switchToDimmerMode command
* ver. 2.1.1 2021-10-20  - numberOfButtons event bug fix; 
* ver. 2.2.0 2021-10-20  - First succesfuly working version with HE!
* ver. 2.2.1 2021-10-23  - added "Reverse button order" preference option
* ver. 2.2.2 2021-11-17  - added battery reporting capability; added buttons handlers for use in Hubutat Dashboards; code cleanup
* ver. 2.2.3 2021-12-01  - added fingerprint for Tuya Remote _TZ3000_pcqjmcud
* ver. 2.2.4 2021-12-05  - added support for 'YSR-MINI-Z Remote TS004F'
* ver. 2.3.0 2022-02-13  - added support for 'Tuya Smart Knob TS004F'
* ver. 2.4.0 2022-03-31  - added support for 'MOES remote TS0044', singleThreaded: true; bug fix: debouncing timer was not started for TS0044
* ver. 2.4.1 2022-04-23 - improved tracing of debouncing logic code; option [overwrite: true] is set explicitely on debouncing timer restart; debounce timer increased to 1000ms  
* ver. 2.4.2 2022-05-07  - added LoraTap 6 button Scene Controller; device.getDataValue bug fix;
* ver. 2.4.3 2022-09-18  - added TS0042 Tuya Zigbee 2 Gang Wireless Smart Switch; removed 'release' event for TS0044 switches (not supported by hardware); 'release' digital event bug fix.
* ver. 2.4.4 2022-10-22  - _TZ3000_vp6clf9d fingerprint correction; importURL changed to dev. branch; added _TZ3000_w8jwkczz and other TS0041, TS0042, TS0043, TS004 fingerprints
* ver. 2.4.5 2022-10-27  - added icasa ICZB-KPD18S 8 button controller.
* ver. 2.4.6 2022-11-20  - added TS004F _TZ3000_ja5osu5g - 1 button!; isTuya() bug fix
* ver. 2.4.7 2022-12-22  - added TS004F _TZ3000_rco1yzb1 LIDL Smart Button SSBM A1; added _TZ3000_u3nv1jwk
* ver. 2.5.0 2023-01-14  - bug fix: battery percentage remaining automatic reporting was not configured, now hardcoded to 8 hours; bug fix: 'released'event; debug info improvements; declared supportedButtonValues attribute
* ver. 2.5.1 2023-01-20  - battery percentage remaining HomeKit compatibility
* ver. 2.5.2 2023-01-28  - _TZ3000_vp6clf9d (TS0044) debouncing; added Loratap TS0046 (6 buttons);
* ver. 2.6.0 2023-01-28  - added healthStatus; Initialize button is disabled;
* ver. 2.6.1 2023-02-05  - added _TZ3000_mh9px7cq; isSmartKnob() typo fix; added capability 'Health Check'; added powerSource attribute 'battery'; added dummy ping() code; added _TZ3000_famkxci2
* ver. 2.6.2 2023-02-23  - added Konke button model: 3AFE280100510001 ; LoraTap _TZ3000_iszegwpd TS0046 buttons 5&6;
* ver. 2.6.3 2023-03-11  - added TS0215 _TYZB01_qm6djpta _TZ3000_fsiepnrh _TZ3000_p6ju8myv; added state.stats{rxCtr,txCtr,rejoinCtr}; added Advanced options; added batteryReportingOptions; battery reporting is not changed by default!
* ver. 2.6.4 2023-04-27  - added Sonoff SNZB-01; added IKEA Tradfri Shortcut Button E1812; added AC0251600NJ/AC0251100NJ OSRAM Lightify Switch Mini; added TS0041 _TZ3000_fa9mlvja 1 button; TS0215A _TZ3000_2izubafb inClusters correction
* ver. 2.6.5 2023-05-15  - TS0215A _TZ3000_pkfazisv iAlarm (Meian) SOS button fingerprint correction; number of buttons and supportedValues correction for SOS buttons; added _TZ3000_abrsvsou
* ver. 2.6.6 2023-05-30  - reverseButton default value bug fix;
* ver. 2.6.9 2023-10-14  - REVERTED BACK TO VERSION 2.6.6 timeStamp 2023/05/30 1:51 PM
* ver. 2.6.10 2023-12-01  - added _TZ3000_ur5fpg7p in the needsDebouncing list; added Sonoff SNZB-01P
* ver. 2.7.0 2024-03-06  - Groovy lint; added TS0021 _TZ3210_3ulg9kpo
* ver. 2.7.1 2024-04-23  - added _TZ3000_wkai4ga5 to the needsDebouncing() list; added TS004F _TZ3000_b3mgfu0d and _TZ3000_czuyt8lz;
* ver. 2.7.2 2024-05-06  - bug fix: TS0044 _TZ3000_vp6clf9d _TZ3000_ur5fpg7p _TZ3000_wkai4ga5 needed to be pushed twice to active a button; Configure button will reset the statistics;
* ver. 2.7.3 2024-06-22  - added TS0041 _TZ3000_s0i14ubi; added TS0041 _TZ3000_mrpevh8p
* ver. 2.7.4 2024-12-03  - debounce for TS0043 TZ3000_gbm10jnj
* ver. 2.8.0 2024-12-04  - added forcedDebounce preference; default debounce timer changed to 1200ms
* ver. 2.8.1 2025-01-12  - added SiHAS models SBM300Z2, SBM300Z3, SBM300Z4, SBM300Z5, SBM300Z6, ISM300Z3
* ver. 2.8.2 2025-05-04  - added TS0044 _TZ3000_5tqxpine
* ver. 2.8.3 2025-10-07  - added TS0041 _TZ3000_rsqqkdxv (by sbohrer)
* ver. 2.8.4 2025-10-21  - added IMOU MultIR ZE2-EN; testing TS0601 _TZE200_nojsjtj2 SOS button (not working for now)
* ver. 2.8.5 2025-11-29  - added HOBEIAN ZG-101ZS TS0044 _TZ3000_bgtzm4ny @bkinmuc ; added TS0044 _TZ3000_a4xycprs _TZ3000_dziaict4 _TZ3000_j61x9rxn _TZ3000_kfu8zapd _TZ3000_ygvf9xzp
* ver. 2.8.6 2025-11-30  - bug fix: wierd TS0041 _TZ3000_rsqqkdxv switch event handling was affecting other devices; debug loggs are automatically disabled after 24 hours; DEFAULT_DEBOUNCE = true
* ver. 2.9.0 2025-12-01  - handleNodeDescRequest()
* ver. 2.9.1 2025-12-22  - added respondToZdoRequests preference; respond to ZDO Node_Desc_request (0x0002) only if the preference is enabled; added TS004F _TZ3000_gwkzibhs @callumgw
* ver. 2.9.2 2026-03-30  - added model TS0215A manufacturer '_TZ3000_0dumfk2', '_TZ3000_ssp0maqm', '_TZ3000_p3fph1go' as a SOS button @callumgw; added TS0041 _TZ3000_8rppvwda @sales8
* ver. 2.9.3 2026-04-27  - added Third Reality 3RSB01085Z (Smart Scene Button S3, 3 buttons) and 3RSB22BZ (Smart Button) support
* ver. 2.9.4 2026-04-28  - Sonoff: added ZDO bind for cluster 0x0001 and ZCL configure-reporting for battery percentage and voltage (min=3600s, max=7200s) to fix false 'offline' status; updated SNZB-01P fingerprint deviceJoinName; added 'lastPushed' timestamp attribute (yyyy-MM-dd HH:mm:ss) @John_Land
* ver. 2.9.5 2026-12-28  - added 'lastPhysicalButtonPushed' attribute @John_Land


----------------------

Reserved:  Scene Control vs Dimming functionality:  TODO

(last edited 2026-12-28)
