package com.ubercharged.driverdriver

import org.json.JSONObject

/** Public catalog IDs. The chip comparison stays on this device, even for an Eden search. */
internal object EdenReports {
    const val EMULATOR = "43bfc023-ec22-422d-8324-048a8ec9f28f"
    const val PLATFORM = "nintendo_switch"

    data class Chip(val key: String, val gpu: String, val id: String)

    // Some models report the same Adreno renderer. Never infer a chip from the GPU alone.
    private val known = listOf(
        Chip("QCS8550", "Adreno 740", "8a3b6468-6ee0-4555-8d2d-27e6b6a99582"),
        Chip("SM8550", "Adreno 740", "37f1a02f-870b-4988-a8b9-b9bc45aab509"),
        Chip("SM8650", "Adreno 750", "8e7f7b34-463b-4bc4-a567-90b0ce253835"),
        Chip("SM8750", "Adreno 830", "a6c19681-2cc9-403c-89af-d06833d926cd"),
        Chip("SM8250", "Adreno 650", "f9b8dfda-2999-42ce-99b9-9b32327ce7a0"),
        Chip("Q-7790", "Adreno 722", "e4363fe2-c4f0-4997-a931-b815fef53afb"),
        Chip("SDM845", "Adreno 630", "7cea90b5-e313-4834-a9b8-ff563a3a3252"),
        Chip("SM8450", "Adreno 730", "6dbc4fba-f69b-4539-a54a-0b4899b9a820"),
        Chip("SM8475", "Adreno 730", "4d94df88-0737-4200-8dd6-1107d8db943a"),
        Chip("SM8635", "Adreno 735", "4368d350-e09e-4fd4-9025-7ed46f2c437f"),
        Chip("SM8850", "Adreno 840", "ae15918b-f109-44be-a88b-a16c90149c5e"),
        Chip("SM7475", "Adreno 725", "67079f37-7af9-42cf-9cf3-728627971fe6"),
        Chip("SM7550", "Adreno 720", "c42ad291-b600-4aa6-af2e-638c696c75c7"),
        Chip("SM7675", "Adreno 720", "f3039079-f0dd-451c-b6d7-8b10c7fd24be"),
        Chip("SM7435", "Adreno 710", "190d24c0-b81f-4269-b3a4-9b24d07dac09"),
        Chip("SM6450", "Adreno 710", "19efd219-da42-4586-a445-deefbbcb2061"),
        Chip("QCM6490", "Adreno 643", "6b464729-f2d7-47cb-800d-0fb359c6c864"),
        Chip("QCS6125", "Adreno 610", "905d4b14-f04c-41c6-8ece-5196aff461ef"),
        Chip("Tensor", "Mali-G78", "7d7b8bc2-e688-46d5-bfaa-72d0a08491df"),
        Chip("GS201", "Mali-G710", "22e91993-cffc-458a-9d9d-20ae757f7597"),
        Chip("Tensor G3", "Mali-G715", "63bbe4c4-8ce7-49ac-9af8-32c5a67127af"),
        Chip("Tensor G4", "Mali-G715", "67089575-820b-4d97-bdd7-b789eb305e23"),
    )

    fun chip(soc: String, renderer: String): Chip? {
        val model = soc.trim()
        val chip = known.singleOrNull { it.key.equals(model, true) } ?: return null
        return chip.takeIf { reportGpuKey(renderer) == it.gpu }
    }

    fun accepts(row: JSONObject): Boolean =
        row.optString("emulatorId") == EMULATOR && row.optJSONObject("emulator")?.optString("id") == EMULATOR &&
            row.optJSONObject("game")?.optJSONObject("system")?.optString("key") == PLATFORM

    fun Chip.matches(report: CommunityReport) =
        report.socId == id && reportGpuKey(report.gpu) == gpu
}
