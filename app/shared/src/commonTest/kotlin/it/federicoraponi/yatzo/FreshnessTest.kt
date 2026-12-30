package it.federicoraponi.yatzo

import io.ktor.http.HttpMethod
import it.federicoraponi.yatzo.net.Freshness
import it.federicoraponi.yatzo.net.Topic
import it.federicoraponi.yatzo.net.touched
import kotlin.test.Test
import kotlin.test.assertEquals

class FreshnessTest {
    @Test
    fun onlyWhatChangedIsOutOfDate() {
        val freshness = Freshness()
        freshness.changed(setOf(Topic.Games))
        freshness.changed(setOf(Topic.Games, Topic.Groups))
        assertEquals(listOf(0, 2, 1), listOf(Topic.Profile, Topic.Games, Topic.Groups).map(freshness::version))
    }

    @Test
    fun readingChangesNothing() {
        for (path in listOf("/me", "/games", "/groups", "/lobbies/ABC234")) assertEquals(emptySet(), touched(HttpMethod.Get, path))
    }

    @Test
    fun everyChangeTellsWhatToReadAgain() {
        assertEquals(Topic.entries.toSet(), touched(HttpMethod.Post, "/games/import"))
        assertEquals(setOf(Topic.Groups), touched(HttpMethod.Patch, "/me"))
        assertEquals(setOf(Topic.Groups), touched(HttpMethod.Delete, "/groups/g1/members/u1"))
        assertEquals(setOf(Topic.Groups), touched(HttpMethod.Post, "/lobbies/ABC234/join"))
        assertEquals(setOf(Topic.Profile), touched(HttpMethod.Post, "/auth/passkey/register/finish?session=x"))
        assertEquals(emptySet(), touched(HttpMethod.Post, "/auth/code"))
    }
}
