package com.android.purebilibili.data.model.response

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.test.assertNotNull

class DynamicOpusAuthorTimestampTest {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun opusDetail_acceptsStringAuthorTimestampAndKeepsInterleavedBody() {
        val payload = """
            {
              "code": 0,
              "data": {
                "item": {
                  "id_str": "1236527093179744277",
                  "type": 0,
                  "modules": [
                    {
                      "module_type": "MODULE_TYPE_TITLE",
                      "module_title": { "text": "新翼神龙卡组考卷，已快速公式答题" }
                    },
                    {
                      "module_type": "MODULE_TYPE_AUTHOR",
                      "module_author": {
                        "mid": 178991353,
                        "name": "凯尔菌",
                        "pub_time": "6天前",
                        "pub_ts": "1786739799",
                        "following": 0
                      }
                    },
                    {
                      "module_type": "MODULE_TYPE_CONTENT",
                      "module_content": {
                        "paragraphs": [
                          {
                            "para_type": 1,
                            "text": {
                              "nodes": [
                                { "word": { "words": "开门见山" } }
                              ]
                            }
                          },
                          {
                            "para_type": 2,
                            "pic": {
                              "pics": [
                                {
                                  "url": "http://i0.hdslb.com/first.jpg",
                                  "width": 1080,
                                  "height": 2400
                                }
                              ]
                            }
                          },
                          {
                            "para_type": 1,
                            "text": {
                              "nodes": [
                                { "word": { "words": "图片后的正文也必须保留" } }
                              ]
                            }
                          }
                        ]
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val item = json.decodeFromString<DynamicDetailResponse>(payload).data?.item

        assertEquals(1786739799L, item?.modules?.module_author?.pub_ts)
        // 正文按「文本 / 图片 / 文本」顺序保留；文本块同时携带富文本节点（word 也会转成 TEXT 节点，
        // 以便渲染 AT / 公式 / emoji 元数据），因此不再整块比较 OpusContentBlock。
        val blocks = assertNotNull(item?.modules?.module_dynamic?.major?.opus?.contentBlocks)
        assertEquals(3, blocks.size)
        val firstText = blocks[0] as OpusContentBlock.Text
        assertEquals("开门见山", firstText.text)
        assertEquals(listOf("RICH_TEXT_NODE_TYPE_TEXT"), firstText.richTextNodes.map { it.type })
        assertEquals(listOf("开门见山"), firstText.richTextNodes.map { it.text })
        assertEquals(
            OpusContentBlock.Image(
                OpusPic(
                    url = "https://i0.hdslb.com/first.jpg",
                    width = 1080,
                    height = 2400
                )
            ),
            blocks[1]
        )
        assertEquals("图片后的正文也必须保留", (blocks[2] as OpusContentBlock.Text).text)
    }

    @Test
    fun opusDetail_acceptsExplicitNullModuleSlotsFromRealResponse() {
        val payload = """
            {
              "code": 0,
              "data": {
                "item": {
                  "id_str": "1236693664944619527",
                  "type": 0,
                  "modules": [
                    {
                      "module_type": "MODULE_TYPE_TITLE",
                      "module_title": { "text": "感觉新翼神龙卡组" },
                      "module_author": null,
                      "module_content": null,
                      "module_stat": null
                    },
                    {
                      "module_type": "MODULE_TYPE_AUTHOR",
                      "module_title": null,
                      "module_author": {
                        "mid": 178991353,
                        "name": "凯尔菌",
                        "pub_ts": "1786778582",
                        "following": 0
                      },
                      "module_content": null,
                      "module_stat": null
                    },
                    {
                      "module_type": "MODULE_TYPE_TRIBEE",
                      "module_title": null,
                      "module_author": null,
                      "module_content": null,
                      "module_stat": null,
                      "module_tribee": {}
                    },
                    {
                      "module_type": "MODULE_TYPE_CONTENT",
                      "module_title": null,
                      "module_author": null,
                      "module_content": {
                        "paragraphs": [
                          {
                            "para_type": 1,
                            "text": {
                              "nodes": [
                                {
                                  "word": { "words": "第一段正文" },
                                  "rich": null,
                                  "formula": null
                                }
                              ]
                            }
                          },
                          {
                            "para_type": 2,
                            "pic": {
                              "pics": [
                                {
                                  "url": "http://i0.hdslb.com/deck.jpg",
                                  "width": 1080,
                                  "height": 2400
                                }
                              ]
                            }
                          },
                          {
                            "para_type": 1,
                            "text": {
                              "nodes": [
                                {
                                  "word": null,
                                  "rich": { "text": "图片后的富文本" },
                                  "formula": null
                                }
                              ]
                            }
                          }
                        ]
                      },
                      "module_stat": null
                    },
                    {
                      "module_type": "MODULE_TYPE_STAT",
                      "module_title": null,
                      "module_author": null,
                      "module_content": null,
                      "module_stat": {
                        "comment": { "count": 52, "forbidden": false },
                        "forward": { "count": 0, "forbidden": false },
                        "like": { "count": 355, "forbidden": false }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val item = json.decodeFromString<DynamicDetailResponse>(payload).data?.item
        val opus = item?.modules?.module_dynamic?.major?.opus

        assertEquals("感觉新翼神龙卡组", opus?.title)
        assertEquals(1786778582L, item?.modules?.module_author?.pub_ts)
        val blocks = assertNotNull(opus?.contentBlocks)
        assertEquals(3, blocks.size)
        val firstText = blocks[0] as OpusContentBlock.Text
        assertEquals("第一段正文", firstText.text)
        assertEquals(listOf("第一段正文"), firstText.richTextNodes.map { it.text })
        assertEquals(
            OpusContentBlock.Image(
                OpusPic(
                    url = "https://i0.hdslb.com/deck.jpg",
                    width = 1080,
                    height = 2400
                )
            ),
            blocks[1]
        )
        // 富文本段落（rich 节点）仍按正文展示，节点文本与纯文本一致。
        val richText = blocks[2] as OpusContentBlock.Text
        assertEquals("图片后的富文本", richText.text)
        assertEquals(listOf("图片后的富文本"), richText.richTextNodes.map { it.text })
        assertEquals(52, item?.modules?.module_stat?.comment?.count)
    }
}
