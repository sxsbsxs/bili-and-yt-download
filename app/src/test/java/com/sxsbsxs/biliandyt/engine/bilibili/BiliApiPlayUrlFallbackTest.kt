package com.sxsbsxs.biliandyt.engine.bilibili

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.sxsbsxs.biliandyt.security.CookieVault
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BiliApiPlayUrlFallbackTest {
    private val server = MockWebServer()
    private lateinit var api: BiliApi
    private lateinit var cookieVault: CookieVault
    private var sessionCookie: String? = null

    private val imgKey = "1234567890abcdef1234567890abcdef"
    private val subKey = "fedcba0987654321fedcba0987654321"
    private val mixinKey = BiliWbiSigner.createMixinKey(imgKey, subKey)

    @Before
    fun setUp() {
        BiliApi.resetWbiCacheForTests()
        server.start()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val rewrittenUrl = request.url.newBuilder()
                    .scheme("http")
                    .host(server.hostName)
                    .port(server.port)
                    .build()
                chain.proceed(request.newBuilder().url(rewrittenUrl).build())
            }
            .build()
        cookieVault = CookieVault(context)
        api = BiliApi(client, cookieVault) { sessionCookie }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun unauthenticated1080pReturnsExactH264DashWithoutFallbackWhenAvailable() {
        server.enqueue(
            MockResponse().setBody(
                """{"code":0,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/$imgKey.png","sub_url":"https://i0.hdslb.com/bfs/wbi/$subKey.png"}}}"""
            )
        )
        server.enqueue(MockResponse().setBody(playUrlResponse(80)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        val dash = result.optJSONObject("data")!!.optJSONObject("dash")!!
        val videos = dash.optJSONArray("video")!!
        val selected = BiliDashTrackSelector.selectVideoTrack(
            (0 until videos.length()).mapNotNull(videos::optJSONObject),
            80
        )
        assertNotNull(selected)
        assertEquals(80, selected!!.optInt("id"))
        assertEquals(7, selected.optInt("codecid"))

        val navRequest = server.takeRequest()
        val playurlRequest = server.takeRequest()
        assertEquals("/x/web-interface/nav", navRequest.requestUrl!!.encodedPath)
        assertEquals("/x/player/wbi/playurl", playurlRequest.requestUrl!!.encodedPath)
        assertEquals("80", playurlRequest.requestUrl!!.queryParameter("qn"))
        assertEquals("1", playurlRequest.requestUrl!!.queryParameter("try_look"))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun bestQualityAcceptsHighestAvailableTrackWithoutDowngradeFallback() {
        server.enqueue(
            MockResponse().setBody(
                """{"code":0,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/$imgKey.png","sub_url":"https://i0.hdslb.com/bfs/wbi/$subKey.png"}}}"""
            )
        )
        server.enqueue(MockResponse().setBody(playUrlResponse(80)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 127)

        assertEquals(0, result.optInt("code"))
        val dash = result.optJSONObject("data")!!.optJSONObject("dash")!!
        val videos = dash.optJSONArray("video")!!
        val selected = BiliDashTrackSelector.selectVideoTrack(
            (0 until videos.length()).mapNotNull(videos::optJSONObject),
            127
        )
        assertNotNull(selected)
        assertEquals(80, selected!!.optInt("id"))

        val navRequest = server.takeRequest()
        val playurlRequest = server.takeRequest()
        assertEquals("/x/web-interface/nav", navRequest.requestUrl!!.encodedPath)
        assertEquals("127", playurlRequest.requestUrl!!.queryParameter("qn"))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun cachesWbiMixinKeyAcrossPlayurlCallsInMemory() {
        server.enqueue(
            MockResponse().setBody(
                """{"code":0,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/$imgKey.png","sub_url":"https://i0.hdslb.com/bfs/wbi/$subKey.png"}}}"""
            )
        )
        server.enqueue(MockResponse().setBody(playUrlResponse(80)))
        server.enqueue(MockResponse().setBody(playUrlResponse(80)))

        api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)
        api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        val nav = server.takeRequest()
        val firstPlayurl = server.takeRequest()
        val secondPlayurl = server.takeRequest()
        assertEquals("/x/web-interface/nav", nav.requestUrl!!.encodedPath)
        assertEquals("/x/player/wbi/playurl", firstPlayurl.requestUrl!!.encodedPath)
        assertEquals("/x/player/wbi/playurl", secondPlayurl.requestUrl!!.encodedPath)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun unauthenticated1080pAcceptsLowerPublicQualityWithoutFallback() {
        server.enqueue(
            MockResponse().setBody(
                """{"code":0,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/$imgKey.png","sub_url":"https://i0.hdslb.com/bfs/wbi/$subKey.png"}}}"""
            )
        )
        server.enqueue(MockResponse().setBody(playUrlResponse(64)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        assertEquals(0, result.optInt("code"))
        assertEquals(64, result.optJSONObject("data")!!.optInt("quality"))
        val navRequest = server.takeRequest()
        val firstPlayurl = server.takeRequest()

        assertEquals("/x/web-interface/nav", navRequest.requestUrl!!.encodedPath)
        assertEquals("/x/player/wbi/playurl", firstPlayurl.requestUrl!!.encodedPath)
        assertEquals("80", firstPlayurl.requestUrl!!.queryParameter("qn"))
        assertEquals("4048", firstPlayurl.requestUrl!!.queryParameter("fnval"))
        assertEquals("0", firstPlayurl.requestUrl!!.queryParameter("fnver"))
        assertEquals("1", firstPlayurl.requestUrl!!.queryParameter("fourk"))
        assertEquals("1", firstPlayurl.requestUrl!!.queryParameter("try_look"))
        assertEquals("170001", firstPlayurl.requestUrl!!.queryParameter("avid"))
        assertEquals("273713", firstPlayurl.requestUrl!!.queryParameter("cid"))
        assertNotNull(firstPlayurl.requestUrl!!.queryParameter("wts"))
        assertTrue(firstPlayurl.requestUrl!!.queryParameter("w_rid").orEmpty().matches(Regex("[0-9a-f]{32}")))

        val wts = firstPlayurl.requestUrl!!.queryParameter("wts")!!.toLong()
        val expected = BiliWbiSigner.sign(
            parameters = mapOf(
                "avid" to "170001",
                "cid" to "273713",
                "qn" to "80",
                "fnval" to "4048",
                "fnver" to "0",
                "fourk" to "1",
                "try_look" to "1"
            ),
            mixinKey = mixinKey,
            timestampSeconds = wts
        )
        assertEquals(expected.wRid, firstPlayurl.requestUrl!!.queryParameter("w_rid"))
        assertEquals(2, server.requestCount) // one nav request and one successful playurl request
    }

    @Test
    fun refreshesWbiKeyOnceForSignatureRejectionBeforeQn64Fallback() {
        val refreshedImgKey = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        val refreshedSubKey = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
        val refreshedMixinKey = BiliWbiSigner.createMixinKey(refreshedImgKey, refreshedSubKey)

        server.enqueue(
            MockResponse().setBody(
                """{"code":0,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/$imgKey.png","sub_url":"https://i0.hdslb.com/bfs/wbi/$subKey.png"}}}"""
            )
        )
        server.enqueue(MockResponse().setBody("""{"code":-403,"message":"signature rejected"}"""))
        server.enqueue(
            MockResponse().setBody(
                """{"code":0,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/$refreshedImgKey.png","sub_url":"https://i0.hdslb.com/bfs/wbi/$refreshedSubKey.png"}}}"""
            )
        )
        server.enqueue(MockResponse().setBody(playUrlResponse(64)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        assertEquals(0, result.optInt("code"))
        val firstNav = server.takeRequest()
        val firstPlayurl = server.takeRequest()
        val refreshedNav = server.takeRequest()
        val fallbackPlayurl = server.takeRequest()
        assertEquals("/x/web-interface/nav", firstNav.requestUrl!!.encodedPath)
        assertEquals("/x/player/wbi/playurl", firstPlayurl.requestUrl!!.encodedPath)
        assertEquals("/x/web-interface/nav", refreshedNav.requestUrl!!.encodedPath)
        assertEquals("/x/player/wbi/playurl", fallbackPlayurl.requestUrl!!.encodedPath)
        assertEquals("64", fallbackPlayurl.requestUrl!!.queryParameter("qn"))
        assertEquals("1", fallbackPlayurl.requestUrl!!.queryParameter("try_look"))

        val fallbackWts = fallbackPlayurl.requestUrl!!.queryParameter("wts")!!.toLong()
        val expected = BiliWbiSigner.sign(
            parameters = mapOf(
                "avid" to "170001",
                "cid" to "273713",
                "qn" to "64",
                "fnval" to "4048",
                "fnver" to "0",
                "fourk" to "1",
                "try_look" to "1"
            ),
            mixinKey = refreshedMixinKey,
            timestampSeconds = fallbackWts
        )
        assertEquals(expected.wRid, fallbackPlayurl.requestUrl!!.queryParameter("w_rid"))
        assertEquals(4, server.requestCount)
    }

    @Test
    fun unauthenticatedPlayurlApiErrorRetriesQn64WithTryLook() {
        server.enqueue(
            MockResponse().setBody(
                """{"code":0,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/$imgKey.png","sub_url":"https://i0.hdslb.com/bfs/wbi/$subKey.png"}}}"""
            )
        )
        server.enqueue(MockResponse().setBody("""{"code":-101,"message":"not logged in"}"""))
        server.enqueue(MockResponse().setBody(playUrlResponse(64)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        assertEquals(0, result.optInt("code"))
        val nav = server.takeRequest()
        val first = server.takeRequest()
        val fallback = server.takeRequest()
        assertEquals("/x/web-interface/nav", nav.requestUrl!!.encodedPath)
        assertEquals("80", first.requestUrl!!.queryParameter("qn"))
        assertEquals("1", first.requestUrl!!.queryParameter("try_look"))
        assertEquals("64", fallback.requestUrl!!.queryParameter("qn"))
        assertEquals("1", fallback.requestUrl!!.queryParameter("try_look"))
        assertEquals(3, server.requestCount)
    }

    @Test
    fun anonymousFallbackContinuesToQn32WithoutDroppingTryLook() {
        server.enqueue(
            MockResponse().setBody(
                """{"code":0,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/$imgKey.png","sub_url":"https://i0.hdslb.com/bfs/wbi/$subKey.png"}}}"""
            )
        )
        server.enqueue(MockResponse().setBody("""{"code":-101,"message":"账号未登录"}"""))
        server.enqueue(MockResponse().setBody("""{"code":-101,"message":"账号未登录"}"""))
        server.enqueue(MockResponse().setBody(playUrlResponse(32)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        assertEquals(32, result.optJSONObject("data")!!.optInt("quality"))
        assertEquals("/x/web-interface/nav", server.takeRequest().requestUrl!!.encodedPath)
        val requests = listOf(server.takeRequest(), server.takeRequest(), server.takeRequest())
        assertEquals(listOf("80", "64", "32"), requests.map { it.requestUrl!!.queryParameter("qn") })
        requests.forEach { request ->
            assertEquals("1", request.requestUrl!!.queryParameter("try_look"))
        }
        assertEquals(4, server.requestCount)
    }

    @Test
    fun expiredSessionFallsBackToAnonymousPublicPlayback() {
        sessionCookie = "SESSDATA=expired"
        server.enqueue(
            MockResponse().setBody(
                """{"code":0,"data":{"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/$imgKey.png","sub_url":"https://i0.hdslb.com/bfs/wbi/$subKey.png"}}}"""
            )
        )
        server.enqueue(MockResponse().setBody("""{"code":-101,"message":"账号未登录"}"""))
        server.enqueue(MockResponse().setBody(playUrlResponse(64)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        assertEquals(64, result.optJSONObject("data")!!.optInt("quality"))
        val nav = server.takeRequest()
        val authenticated = server.takeRequest()
        val anonymous = server.takeRequest()
        assertNull(nav.getHeader("Cookie"))
        assertEquals("SESSDATA=expired", authenticated.getHeader("Cookie"))
        assertNull(authenticated.requestUrl!!.queryParameter("try_look"))
        assertNull(anonymous.getHeader("Cookie"))
        assertEquals("64", anonymous.requestUrl!!.queryParameter("qn"))
        assertEquals("1", anonymous.requestUrl!!.queryParameter("try_look"))
    }

    private fun playUrlResponse(quality: Int): String =
        """{
            "code":0,
            "data":{
                "quality":$quality,
                "dash":{
                    "video":[
                        {"id":$quality,"codecid":7,"bandwidth":1200000,"baseUrl":"https://cdn.example/video.m4s","backupUrl":[]}
                    ],
                    "audio":[
                        {"id":30280,"bandwidth":192000,"baseUrl":"https://cdn.example/audio.m4s","backupUrl":[]}
                    ]
                }
            }
        }"""
}
