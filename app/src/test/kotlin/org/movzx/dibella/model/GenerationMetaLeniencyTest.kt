package org.movzx.dibella.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Covers the feed page failure: Civitai writes free-form generation metadata, and one unexpected
 * shape used to drop every item in the page.
 */
class GenerationMetaLeniencyTest {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(CivitaiApiResponse::class.java)

    private val payload =
        """
        {"items":[
          {"id":1,"url":"https://image.civitai.com/a/1.png","width":8,"height":8,"nsfw":false,
           "type":"image","hash":"x","baseModel":"SD 1.5",
           "meta":{"Model":"RealVisXL V5.0","prompt":"a cat","steps":30,"seed":1,
                   "Size":"1024x1024","Version":"1.10.1","hashes":{"sha256":"ab"},
                   "cfgScale":7,"clipSkip":2,"workflow":"{\"nodes\":[]}",
                   "extra":{"anything":true},"sourceImage":{"id":5},
                   "Lora_0 Model name":"detail.safetensors"}},
          {"id":2,"url":"https://image.civitai.com/a/2.png","width":8,"height":8,"nsfw":false,
           "type":"image","hash":"y",
           "meta":{"prompt":"a dog","steps":20,
                   "models":["urn:air:sdxl:checkpoint:civitai:643227@770375"],
                   "resources":[{"name":"lora.safetensors","type":"lora","weight":0.8}]}},
          {"id":3,"url":"https://image.civitai.com/a/3.png","width":8,"height":8,"nsfw":false,
           "type":"image","hash":"z"},
          {"id":4,"url":"https://image.civitai.com/a/4.png","width":8,"height":8,"nsfw":false,
           "type":"image","hash":"w","meta":null},
          {"id":5,"url":"https://image.civitai.com/a/5.png","width":8,"height":8,"nsfw":false,
           "type":"image","hash":"v",
           "meta":{"Model":"Animagine XL","cfgScale":"7","steps":"28","seed":"1234"}}
        ],"metadata":{"nextCursor":"feed:10118:64479274"}}
        """.trimIndent()

    @Test
    fun `unknown metadata keys do not drop the page`() {
        val response = adapter.fromJson(payload)!!

        assertEquals(5, response.items.size)
        assertEquals("feed:10118:64479274", response.metadata.nextCursor)
    }

    @Test
    fun `declared metadata fields parse and undeclared keys are skipped`() {
        val meta = adapter.fromJson(payload)!!.items[0].meta!!

        assertEquals("RealVisXL V5.0", meta.Model)
        assertEquals("a cat", meta.prompt)
        assertEquals(30, meta.steps)
        assertEquals(1L, meta.seed)
        assertEquals(7f, meta.cfgScale)
    }

    @Test
    fun `an item without meta parses`() {
        val items = adapter.fromJson(payload)!!.items

        assertNull(items[2].meta)
        assertNull(items[3].meta)
    }

    @Test
    fun `numeric metadata written as strings is coerced without dropping the page`() {
        val items = adapter.fromJson(payload)!!.items
        val meta = items[4].meta!!

        assertEquals("Animagine XL", meta.Model)
        assertEquals(7f, meta.cfgScale)
        assertEquals(28, meta.steps)
        assertEquals(1234L, meta.seed)
    }

    @Test
    fun `metadata without a model parses`() {
        val meta = adapter.fromJson(payload)!!.items[1].meta!!

        assertNull(meta.Model)
        assertEquals("a dog", meta.prompt)
        assertEquals("lora.safetensors", meta.resources!!.single().name)
    }
}
