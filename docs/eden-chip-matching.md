# Eden hardware matching

In **Games → Eden only**, **Same chip only** checks whether a community report matches both your device’s chip and its detected graphics processor. **Same GPU only** is broader. For example, two devices can both report Adreno 740 while one uses SM8550 and the other uses QCS8550. You can switch back to **Show all reports** at any time.

DD checks both the Eden emulator identifier and the game platform. It only counts reports loaded so far. Load more before assuming there are no matches. A match helps you find similar setups. It cannot tell you whether a driver will work or change your settings. If Android does not supply a recognized model or the graphics processor disagrees, DD leaves the chip filter out. A GPU family selected manually in the app cannot establish a hardware match.

## Supported comparisons in 0.9.5

Each pair was checked against [EmuReady’s chip catalog](https://www.emuready.com/api/mobile/trpc/socs.get?input=%7B%22json%22%3A%7B%22limit%22%3A500%7D%7D) on December 31, 2026. The linked hardware references cover the 16 additions in this build. The comparison uses the actual report’s chip ID and GPU. Devices marketed under the same name can report a different model.

| Android chip model | EmuReady listing | GPU |
| --- | --- | --- |
| `QCS8550` | Dragonwing QCS8550 | Adreno 740 |
| `SM8550` | Snapdragon 8 Gen 2 | Adreno 740 |
| `SM8650` | Snapdragon 8 Gen 3 | Adreno 750 |
| `SM8750` | Snapdragon 8 Elite | Adreno 830 |
| `SM8250` | Snapdragon 865 | Adreno 650 |
| `Q-7790` | Dragonwing Q-7790 | Adreno 722 |
| `SDM845` | [Snapdragon 845](https://www.qualcomm.com/processors/application-processors/products/sdm845) | Adreno 630 |
| `SM8450` | [Snapdragon 8 Gen 1](https://www.qualcomm.com/content/dam/qcomm-martech/dm-assets/documents/snapdragon-8-gen-1-mobile-platform-product-brief.pdf#page=2) | Adreno 730 |
| `SM8475` | [Snapdragon 8+ Gen 1](https://www.qualcomm.com/content/dam/qcomm-martech/dm-assets/documents/Snapdragon-8-plus-Gen-1-Product-Brief.pdf#page=2) | Adreno 730 |
| `SM8635` | [Snapdragon 8s Gen 3](https://docs.qualcomm.com/doc/87-73942-1/87-73942-1_REV_B_Snapdragon_8s_Gen_3_Mobile_Platform_Product_Brief.pdf#page=2) | Adreno 735 |
| `SM8850` | [Snapdragon 8 Elite Gen 5](https://www.qualcomm.com/smartphones/products/8-series/snapdragon-8-elite-gen-5) | Adreno 840 |
| `SM7475` | [Snapdragon 7+ Gen 2](https://docs.qualcomm.com/doc/87-43682-1/87-43682-1_REV_A_Snapdragon_7__Gen_2_Mobile_Platform_Product_Brief.pdf#page=2) | Adreno 725 |
| `SM7550` | [Snapdragon 7 Gen 3](https://docs.qualcomm.com/doc/87-64372-1/87-64372-1_REV_A_Snapdragon_7_gen_3_Mobile_Platform_Product_Brief.pdf#page=2) | Adreno 720 |
| `SM7675` | [Snapdragon 7+ Gen 3](https://docs.qualcomm.com/doc/87-73943-1/87-73943-1_REV_E_Snapdragon_7__Gen_3_Mobile_Platform_Product_Brief.pdf#page=2) | Adreno 720 |
| `SM7435` | [Snapdragon 7s Gen 2](https://docs.qualcomm.com/doc/87-64361-1/87-64361-1_REV_B_Snapdragon_7s_Gen_2_Mobile_Platform_Product_Brief.pdf#page=2) | Adreno 710 |
| `SM6450` | [Snapdragon 6 Gen 1](https://www.qualcomm.com/content/dam/qcomm-martech/dm-assets/documents/09162022_Prod_Brief_QCOM_SD_6_Gen_1.pdf#page=2) | Adreno 710 |
| `QCM6490` | [Dragonwing QCM6490](https://www.qualcomm.com/content/dam/qcomm-martech/dm-assets/documents/qcs-qcm6490-product-brief_87-28733-1.pdf#page=2) | Adreno 643 |
| `QCS6125` | [Dragonwing QCS6125](https://www.qualcomm.com/content/dam/qcomm-martech/dm-assets/documents/application-processors-selection-guide.pdf#page=9) | Adreno 610 |
| `Tensor` | [Tensor G1](https://android.googlesource.com/device/google/gs101/%2B/refs/heads/android13-mainline-go-mediaprovider-release/device-common.mk) | Mali-G78 |
| `GS201` | [Tensor G2](https://android.googlesource.com/device/google/gs201/%2B/refs/heads/main/device-common.mk) | Mali-G710 |
| `Tensor G3` | [Tensor G3](https://android.googlesource.com/device/google/zuma/%2B/14d45488d7a5561482ebf8fa2d954dad8e6c3c90/vendor.prop) | Mali-G715 |
| `Tensor G4` | [Tensor G4](https://android.googlesource.com/device/google/zumapro/%2B/378d68ee759f976eadf2f51619dcc1a62259f05d/vendor.prop) | Mali-G715 |

## What a match allows

Reports are for comparison. In particular, finding a Tensor or Mali report never enables an Adreno driver recommendation. The [Eden guide](eden-preview.md) describes the separate checks for a driver you have already tested yourself.

For maintainers, the allowlist lives in [EdenReports.kt](../app/src/main/java/com/ubercharged/driverdriver/EdenReports.kt). Before adding a row, check the reported Android model, the actual GPU and the public chip ID together. Add a positive and a conflicting match to [ReportGpuTest.kt](../app/src/test/java/com/ubercharged/driverdriver/ReportGpuTest.kt). Do not infer a model from a GPU label or a marketing name alone.
