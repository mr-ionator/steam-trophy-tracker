package io.github.mrionator.trophytracker.core.steam

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

// Wire formats of the Steam Web API. Field names follow Steam's JSON exactly.

@Serializable
internal data class ResolveVanityEnvelope(val response: ResolveVanityResponse)

@Serializable
internal data class ResolveVanityResponse(val success: Int = 0, val steamid: String? = null)

@Serializable
internal data class PlayerSummariesEnvelope(val response: PlayerSummariesResponse)

@Serializable
internal data class PlayerSummariesResponse(val players: List<PlayerSummaryDto> = emptyList())

@Serializable
internal data class PlayerSummaryDto(
    val steamid: String,
    val personaname: String = "",
    val avatarfull: String? = null,
    val profileurl: String? = null,
    val communityvisibilitystate: Int = 1,
    val gameid: String? = null,
)

@Serializable
internal data class GamesEnvelope(val response: GamesResponse = GamesResponse())

@Serializable
internal data class GamesResponse(
    @SerialName("game_count") val gameCount: Int? = null,
    @SerialName("total_count") val totalCount: Int? = null,
    val games: List<GameDto>? = null,
)

@Serializable
internal data class GameDto(
    val appid: Long,
    val name: String = "",
    @SerialName("img_icon_url") val imgIconUrl: String? = null,
    @SerialName("playtime_forever") val playtimeForever: Int = 0,
    @SerialName("playtime_2weeks") val playtime2Weeks: Int = 0,
    @SerialName("rtime_last_played") val rtimeLastPlayed: Long = 0,
    @SerialName("has_community_visible_stats") val hasCommunityVisibleStats: Boolean? = null,
)

@Serializable
internal data class PlayerStatsEnvelope(val playerstats: PlayerStatsDto)

@Serializable
internal data class PlayerStatsDto(
    val gameName: String? = null,
    val achievements: List<PlayerAchievementDto>? = null,
    val success: Boolean = false,
    val error: String? = null,
)

@Serializable
internal data class PlayerAchievementDto(
    val apiname: String,
    val achieved: Int = 0,
    val unlocktime: Long = 0,
    val name: String? = null,
    val description: String? = null,
)

@Serializable
internal data class SchemaEnvelope(val game: SchemaGameDto = SchemaGameDto())

@Serializable
internal data class SchemaGameDto(
    val gameName: String? = null,
    val availableGameStats: AvailableGameStatsDto? = null,
)

@Serializable
internal data class AvailableGameStatsDto(val achievements: List<SchemaAchievementDto>? = null)

@Serializable
internal data class SchemaAchievementDto(
    val name: String,
    val displayName: String = "",
    val hidden: Int = 0,
    val description: String? = null,
    val icon: String? = null,
    val icongray: String? = null,
)

@Serializable
internal data class GlobalPercentagesEnvelope(val achievementpercentages: GlobalPercentagesDto = GlobalPercentagesDto())

@Serializable
internal data class GlobalPercentagesDto(val achievements: List<GlobalPercentDto> = emptyList())

/** Steam has sent `percent` both as a number and as a string, so it is read as raw JSON. */
@Serializable
internal data class GlobalPercentDto(val name: String, val percent: JsonElement? = null)
