package com.sxsbsxs.biliandyt.engine.bilibili

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BiliCollectionParserTest {
    @Test
    fun parsesArchiveRowsAndPageMetadata() {
        val json = JSONObject(
            """{
                "data": {
                    "archives": [
                        {"aid": 123, "bvid": "BV1xx411c7mD", "title": "Video A", "pic": "https://img.example/a.jpg", "duration": 125},
                        {"archive": {"aid": 456, "bvid": "BV1yy411c7mE", "title": "Video B", "cover": "https://img.example/b.jpg", "duration": 90}}
                    ],
                    "page": {"total": 5}
                }
            }"""
        )
        val parsed = BiliCollectionParser.parseArchives(json, page = 1, pageSize = 2)
        assertEquals(2, parsed.entries.size)
        assertEquals(123L, parsed.entries[0].aid)
        assertEquals(456L, parsed.entries[1].aid)
        assertEquals("https://img.example/b.jpg", parsed.entries[1].cover)
        assertEquals(5, parsed.total)
        assertTrue(parsed.hasMore)
    }

    @Test
    fun parsesFavoriteMediaListAndDurationString() {
        val json = JSONObject(
            """{
                "data": {
                    "medias": [
                        {"id": 789, "title": "Favorite video", "duration": "1:30"}
                    ],
                    "info": {"media_count": 1}
                }
            }"""
        )
        val parsed = BiliCollectionParser.parseArchives(json, page = 1, pageSize = 20)
        assertEquals(1, parsed.entries.size)
        assertEquals(789L, parsed.entries.single().aid)
        assertEquals(90L, parsed.entries.single().durationSeconds)
        assertEquals(false, parsed.hasMore)
    }
}
