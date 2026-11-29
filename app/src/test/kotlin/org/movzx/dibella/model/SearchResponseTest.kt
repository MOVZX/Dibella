package org.movzx.dibella.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchResponseTest {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(SearchResponse::class.java)

    private val payload =
        """
        {"result":{"data":{"json":{
          "items":[
            {"id":1780072,"name":"a.png","url":"e7fe64af-42b8-4854-8049-8e78da117d6c",
             "nsfwLevel":1,"width":1536,"height":640,"type":"image","thumbnailUrl":null},
            {"id":2,"name":"b.mp4","url":"11111111-2222-3333-4444-555555555555",
             "nsfwLevel":8,"width":720,"height":1280,"type":"video","extraUnknownField":{"a":1}}
          ],
          "nextCursor":10,"correctedQuery":null,"refused":false,"latencyMs":12
        }}}}
        """.trimIndent()

    @Test
    fun `parses the tRPC envelope used by semanticImageSearch`() {
        val response = adapter.fromJson(payload)!!
        val json = response.data.json

        assertEquals(2, json.items.size)
        assertEquals(1780072L, json.items[0].id)
        assertEquals("e7fe64af-42b8-4854-8049-8e78da117d6c", json.items[0].url)
        assertEquals("video", json.items[1].type)
        assertEquals(8, json.items[1].nsfwLevel)
        assertEquals(10, json.nextCursor)
        assertEquals(false, json.refused)
        assertNull(json.correctedQuery)
    }

    @Test
    fun `parses the superjson envelope seen on device`() {
        val payload =
            """
            {"result":{"data":{"json":{"items":[],"nextCursor":null,"correctedQuery":null,
              "refused":false,"latencyMs":9},
              "meta":{"values":{"nextCursor":["undefined"]},"versions":[2]}}},
             "meta":{"values":{"data":{"json":{"latencyMs":["n"]}}},"versions":[2]}}
            """.trimIndent()

        val json = adapter.fromJson(payload)!!.payload()

        assertTrue(json.items.isEmpty())
        assertNull(json.nextCursor)
    }

    @Test
    fun `parses a bare data envelope`() {
        val json =
            adapter
                .fromJson(
                    """{"data":{"json":{"items":[{"id":7,"url":"u","width":1,"height":1,
                       "nsfwLevel":1,"type":"image"}],"nextCursor":3}}}"""
                )!!
                .payload()

        assertEquals(1, json.items.size)
        assertEquals(3, json.nextCursor)
    }

    @Test
    fun `empty items parse as an empty list`() {
        val json =
            adapter
                .fromJson(
                    """{"result":{"data":{"json":{"items":[],"nextCursor":null,"refused":false}}}}"""
                )!!
                .data
                .json

        assertTrue(json.items.isEmpty())
        assertNull(json.nextCursor)
    }
}
