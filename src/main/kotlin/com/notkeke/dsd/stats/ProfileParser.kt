package com.notkeke.dsd.stats

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.notkeke.dsd.core.net.ApiErrorMapper

/**
 * Parses a Hypixel v2 `skyblock/profiles` response into [PlayerDungeonStats].
 *
 * Everything else is decided later: the base64 NBT blobs are passed through untouched (only
 * `mc/McContainerScan` may decode them) and the owned/missing projection is computed by
 * [ItemScanner]. Error strings are the exact DSD user-facing texts from spec §8, without the
 * `DSD (StatsDisplay)> ` chat prefix.
 */
object ProfileParser {

    /**
     * @param uuid the player's UUID, dashed or undashed (the profile member map is keyed without
     *             dashes).
     * @param displayName the name used in error strings; defaults to [uuid] for direct calls.
     */
    fun parse(
        json: String,
        uuid: String,
        displayName: String = uuid,
    ): ParseResult<PlayerDungeonStats> = runCatching {
        parseInternal(json, uuid, displayName)
    }.getOrElse { error ->
        processingFailure(displayName, error)
    }

    private fun parseInternal(json: String, uuid: String, name: String): ParseResult<PlayerDungeonStats> {
        val root = runCatching { JsonParser.parseString(json) }.getOrElse { error ->
            return processingFailure(name, error)
        }
        if (!root.isJsonObject) {
            return ParseResult.Failure("Error processing $name: response is not a JSON object")
        }

        val rootObject = root.asJsonObject

        // A 200 body can still be a failure: Hypixel reports it with success:false and a cause.
        if (rootObject.booleanOrNull("success") == false) {
            return ParseResult.Failure(ApiErrorMapper.errorLine(200, rootObject.causeOrNull()))
        }

        val memberKey = uuid.replace("-", "").lowercase()
        val profiles = rootObject.array("profiles")
            ?.mapNotNull { element -> element.takeIf { it.isJsonObject }?.asJsonObject }
            ?: emptyList()

        // The selected profile wins, but only when it actually carries this member.
        val chosen = profiles.firstOrNull { profile ->
            profile.bool("selected") && profile.objectOrNull("members")?.has(memberKey) == true
        } ?: profiles.firstOrNull { profile ->
            profile.objectOrNull("members")?.has(memberKey) == true
        } ?: return ParseResult.Failure("No profile data for $name")

        val member = chosen.objectOrNull("members")?.objectOrNull(memberKey)
            ?: return ParseResult.Failure("No profile data for $name")

        val dungeons = member.objectOrNull("dungeons")?.takeIf { it.size() > 0 }
            ?: return ParseResult.Failure("No dungeon data for $name")

        val dungeonTypes = dungeons.objectOrNull("dungeon_types")
        val catacombs = dungeonTypes?.objectOrNull("catacombs")
        val master = dungeonTypes?.objectOrNull("master_catacombs")
        val playerClasses = dungeons.objectOrNull("player_classes")

        val classes = DungeonClass.entries.associateWith { dungeonClass ->
            val experience = playerClasses?.let { classes ->
                dungeonClass.apiKeys.firstNotNullOfOrNull { key ->
                    classes.objectOrNull(key)?.long("experience")
                }
            } ?: 0L
            XpTable.levelWithProgress(experience)
        }

        val inventory = member.objectOrNull("inventory")
        val armorPayload = inventory?.objectOrNull("inv_armor")?.string("data")

        return ParseResult.Success(
            PlayerDungeonStats(
                name = name,
                catacombs = XpTable.levelWithProgress(catacombs?.long("experience") ?: 0L),
                secrets = dungeons.long("secrets") ?: 0L,
                totalRuns = runCount(catacombs) + runCount(master),
                classes = classes,
                magicalPower = member.objectOrNull("accessory_bag_storage")?.long("highest_magical_power") ?: 0L,
                normalFloors = floorRecords(catacombs, FloorRecord.NORMAL_LABELS) { index -> index.toString() },
                masterFloors = floorRecords(master, FloorRecord.MASTER_LABELS) { index -> (index + 1).toString() },
                armorPayload = armorPayload,
                itemPayloads = itemPayloads(member, inventory, armorPayload),
                pets = pets(member),
            ),
        )
    }

    /** `milestone_completions` for every floor, excluding the `total` summary key. */
    private fun runCount(type: JsonObject?): Long {
        val milestones = type?.objectOrNull("milestone_completions") ?: return 0L
        return milestones.entrySet()
            .filterNot { it.key == "total" }
            .sumOf { entry -> entry.value.longOrZero() }
    }

    /**
     * Maps API floor keys onto the canonical [labels] order. Normal floors use the key as-is (`0` is
     * the Entrance), master floors use `index + 1`, so `best` and out-of-range keys are simply never
     * looked up.
     */
    private fun floorRecords(
        type: JsonObject?,
        labels: List<String>,
        keyOf: (Int) -> String,
    ): List<FloorRecord> {
        val s = type?.objectOrNull("fastest_time_s")
        val sPlus = type?.objectOrNull("fastest_time_s_plus")
        val comp = type?.objectOrNull("fastest_time")
        return labels.indices.map { index ->
            val key = keyOf(index)
            FloorRecord(s = s?.long(key), sPlus = sPlus?.long(key), comp = comp?.long(key))
        }
    }

    /** Every scannable container, in the order documented by spec §7. */
    private fun itemPayloads(
        member: JsonObject,
        inventory: JsonObject?,
        armorPayload: String?,
    ): List<String> {
        val payloads = mutableListOf<String>()
        inventory?.objectOrNull("inv_contents")?.string("data")?.let(payloads::add)
        armorPayload?.let(payloads::add)
        inventory?.objectOrNull("ender_chest_contents")?.string("data")?.let(payloads::add)

        val backpacks = inventory?.objectOrNull("backpack_contents")
        if (backpacks != null) {
            for (key in backpacks.keySet().sorted()) {
                backpacks.objectOrNull(key)?.string("data")?.let(payloads::add)
            }
        }

        val sets = member.objectOrNull("loadout")?.objectOrNull("armor")
        if (sets != null) {
            for (setId in sets.keySet().sorted()) {
                val set = sets.objectOrNull(setId) ?: continue
                for (slot in set.keySet().sorted()) {
                    set.objectOrNull(slot)?.string("data")?.let(payloads::add)
                }
            }
        }
        return payloads
    }

    private fun pets(member: JsonObject): List<String> =
        member.objectOrNull("pets_data")?.array("pets")
            ?.mapNotNull { element -> element.takeIf { it.isJsonObject }?.asJsonObject?.string("type") }
            ?: emptyList()

    private fun processingFailure(name: String, error: Throwable): ParseResult<PlayerDungeonStats> =
        ParseResult.Failure("Error processing $name: ${error.message ?: error.javaClass.simpleName}")

    /** API keys for each class, primary first; `berserk` is tolerated for old/handwritten payloads. */
    private val DungeonClass.apiKeys: List<String>
        get() = when (this) {
            DungeonClass.ARCHER -> listOf("archer")
            DungeonClass.BERSERK -> listOf("berserker", "berserk")
            DungeonClass.HEALER -> listOf("healer")
            DungeonClass.MAGE -> listOf("mage")
            DungeonClass.TANK -> listOf("tank")
        }

    private fun JsonObject.objectOrNull(key: String): JsonObject? =
        get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.array(key: String) =
        get(key)?.takeIf { it.isJsonArray }?.asJsonArray

    private fun JsonObject.string(key: String): String? =
        get(key)
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
            ?.takeIf { it.isNotBlank() }

    private fun JsonObject.long(key: String): Long? =
        get(key)?.let { element -> runCatching { element.asLong }.getOrNull() }

    private fun JsonObject.bool(key: String): Boolean =
        get(key)
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }
            ?.asBoolean
            ?: false

    /** Tri-state boolean, so a missing or malformed `success` is not mistaken for `false`. */
    private fun JsonObject.booleanOrNull(key: String): Boolean? =
        get(key)
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }
            ?.asBoolean

    /** Hypixel's `cause` field, when the body carries a non-blank one. */
    private fun JsonObject.causeOrNull(): String? =
        get("cause")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun JsonElement.longOrZero(): Long = runCatching { asLong }.getOrDefault(0L)
}
