package com.example

import com.example.data.YouTubeUrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeUrlParserTest {

    @Test
    fun `parse standard watch url`() {
        val parsed = YouTubeUrlParser.parse("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=42s")
        assertNotNull(parsed)
        assertEquals("dQw4w9WgXcQ", parsed?.videoId)
        assertFalse(parsed!!.isShorts)
    }

    @Test
    fun `parse shorts url`() {
        val parsed = YouTubeUrlParser.parse("https://youtube.com/shorts/abc123XYZ_9?feature=share")
        assertNotNull(parsed)
        assertEquals("abc123XYZ_9", parsed?.videoId)
        assertTrue(parsed!!.isShorts)
    }

    @Test
    fun `parse youtu be shortened url without scheme`() {
        val parsed = YouTubeUrlParser.parse("youtu.be/M7lc1UVf-VE?si=test123")
        assertNotNull(parsed)
        assertEquals("M7lc1UVf-VE", parsed?.videoId)
        assertFalse(parsed!!.isShorts)
    }

    @Test
    fun `reject invalid urls`() {
        assertNull(YouTubeUrlParser.parse(""))
        assertNull(YouTubeUrlParser.parse("https://vimeo.com/123456789"))
        assertNull(YouTubeUrlParser.parse("https://www.youtube.com/watch?v=short"))
    }

    @Test
    fun `build thumbnail variants`() {
        val thumbs = YouTubeUrlParser.buildThumbnails("dQw4w9WgXcQ")
        assertEquals(3, thumbs.size)
        assertEquals("https://img.youtube.com/vi/dQw4w9WgXcQ/maxresdefault.jpg", thumbs[0].url)
        assertEquals("https://img.youtube.com/vi/dQw4w9WgXcQ/hqdefault.jpg", thumbs[1].url)
        assertEquals("https://img.youtube.com/vi/dQw4w9WgXcQ/mqdefault.jpg", thumbs[2].url)
    }
}
