package io.github.mrionator.trophytracker.core

import io.github.mrionator.trophytracker.core.steam.ProfileInput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileInputTest {
    @Test fun steamId64() =
        assertEquals(ProfileInput.SteamId64("76561197960287930"), ProfileInput.parse(" 76561197960287930 "))

    @Test fun profilesUrl() = assertEquals(
        ProfileInput.SteamId64("76561197960287930"),
        ProfileInput.parse("https://steamcommunity.com/profiles/76561197960287930/"),
    )

    @Test fun vanityUrl() =
        assertEquals(ProfileInput.Vanity("gabelogannewell"), ProfileInput.parse("steamcommunity.com/id/gabelogannewell/games"))

    @Test fun bareVanity() = assertEquals(ProfileInput.Vanity("my_name-1"), ProfileInput.parse("my_name-1"))

    @Test fun rejectsJunk() {
        assertNull(ProfileInput.parse(""))
        assertNull(ProfileInput.parse("https://example.com/user"))
        assertNull(ProfileInput.parse("has spaces"))
        assertNull(ProfileInput.parse("x"))
    }
}
