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
    fun standard1080pReturnsExactH264DashWithoutWbiRequest() {
        server.enqueue(MockResponse().setBody(playUrlResponse(80)))

        val result = api.getPlayUrl(
            aid = 170001L,
            cid = 273713L,
            quality = 80,
            bvid = "BV17x411w7KC"
        )

        val videos = result.optJSONObject("data")!!.optJSONObject("dash")!!
            .optJSONArray("video")!!
        val selected = BiliDashTrackSelector.selectVideoTrack(
            (0 until videos.length()).mapNotNull(videos::optJSONObject),
            80
        )
        assertNotNull(selected)
        assertEquals(80, selected!!.optInt("id"))
        assertEquals(7, selected.optInt("codecid"))

        val request = server.takeRequest()
        assertEquals("/x/player/playurl", request.requestUrl!!.encodedPath)
        assertEquals("80", request.requestUrl!!.queryParameter("qn"))
        assertEquals("1", request.requestUrl!!.queryParameter("try_look"))
        assertEquals("BV17x411w7KC", request.requestUrl!!.queryParameter("bvid"))
        assertNull(request.requestUrl!!.queryParameter("avid"))
        assertEquals("273713", request.requestUrl!!.queryParameter("cid"))
        assertNull(request.requestUrl!!.queryParameter("w_rid"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun bestQualityAcceptsHighestAvailableTrackWithoutDowngradeFallback() {
        server.enqueue(MockResponse().setBody(playUrlResponse(80)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 127)

        val videos = result.optJSONObject("data")!!.optJSONObject("dash")!!
            .optJSONArray("video")!!
        val selected = BiliDashTrackSelector.selectVideoTrack(
            (0 until videos.length()).mapNotNull(videos::optJSONObject),
            127
        )
        assertNotNull(selected)
        assertEquals(80, selected!!.optInt("id"))
        assertEquals("/x/player/playurl", server.takeRequest().requestUrl!!.encodedPath)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun wbiCompatibilityFallbackCachesMixinKeyAcrossCalls() {
        server.enqueue(MockResponse().setBody("""{"code":-403,"message":"try WBI"}"""))
        server.enqueue(MockResponse().setBody(navResponse(code = 0, imgKey, subKey)))
        server.enqueue(MockResponse().setBody(playUrlResponse(80)))
        server.enqueue(MockResponse().setBody("""{"code":-403,"message":"try WBI"}"""))
        server.enqueue(MockResponse().setBody(playUrlResponse(80)))

        api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)
        api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        val paths = (1..5).map { server.takeRequest().requestUrl!!.encodedPath }
        assertEquals(
            listOf(
                "/x/player/playurl",
                "/x/web-interface/nav",
                "/x/player/wbi/playurl",
                "/x/player/playurl",
                "/x/player/wbi/playurl"
            ),
            paths
        )
        assertEquals(5, server.requestCount)
    }

    @Test
    fun unauthenticated1080pAcceptsLowerPublicQualityWithoutFallback() {
        server.enqueue(MockResponse().setBody(playUrlResponse(64)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        assertEquals(0, result.optInt("code"))
        assertEquals(64, result.optJSONObject("data")!!.optInt("quality"))
        val request = server.takeRequest()
        assertEquals("/x/player/playurl", request.requestUrl!!.encodedPath)
        assertEquals("80", request.requestUrl!!.queryParameter("qn"))
        assertEquals("4048", request.requestUrl!!.queryParameter("fnval"))
        assertEquals("0", request.requestUrl!!.queryParameter("fnver"))
        assertEquals("1", request.requestUrl!!.queryParameter("fourk"))
        assertEquals("1", request.requestUrl!!.queryParameter("try_look"))
        assertNull(request.requestUrl!!.queryParameter("wts"))
        assertNull(request.requestUrl!!.queryParameter("w_rid"))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun refreshesWbiKeyOnceForSignatureRejectionBeforeQn64Fallback() {
        val refreshedImgKey = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        val refreshedSubKey = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
        val refreshedMixinKey = BiliWbiSigner.createMixinKey(refreshedImgKey, refreshedSubKey)

        server.enqueue(MockResponse().setBody("""{"code":-403,"message":"try WBI"}"""))
        server.enqueue(MockResponse().setBody(navResponse(0, imgKey, subKey)))
        server.enqueue(MockResponse().setBody("""{"code":-403,"message":"signature rejected"}"""))
        server.enqueue(MockResponse().setBody("""{"code":-403,"message":"try WBI"}"""))
        server.enqueue(MockResponse().setBody(navResponse(0, refreshedImgKey, refreshedSubKey)))
        server.enqueue(MockResponse().setBody(playUrlResponse(64)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        assertEquals(0, result.optInt("code"))
        val requests = (1..6).map { server.takeRequest() }
        assertEquals(
            listOf(
                "/x/player/playurl",
                "/x/web-interface/nav",
                "/x/player/wbi/playurl",
                "/x/player/playurl",
                "/x/web-interface/nav",
                "/x/player/wbi/playurl"
            ),
            requests.map { it.requestUrl!!.encodedPath }
        )
        val fallback = requests.last()
        assertEquals("64", fallback.requestUrl!!.queryParameter("qn"))
        assertEquals("1", fallback.requestUrl!!.queryParameter("try_look"))
        val wts = fallback.requestUrl!!.queryParameter("wts")!!.toLong()
        val expected = BiliWbiSigner.sign(
            parameters = BiliApi.buildPlayUrlParameters(
                aid = 170001L,
                cid = 273713L,
                quality = 64,
                hasSessionCookie = false
            ),
            mixinKey = refreshedMixinKey,
            timestampSeconds = wts
        )
        assertEquals(expected.wRid, fallback.requestUrl!!.queryParameter("w_rid"))
        assertEquals(6, server.requestCount)
    }

    @Test
    fun unauthenticatedPlayurlApiErrorRetriesQn64WithTryLook() {
        server.enqueue(MockResponse().setBody("""{"code":-101,"message":"not logged in"}"""))
        server.enqueue(MockResponse().setBody(playUrlResponse(64)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        assertEquals(0, result.optInt("code"))
        val requests = listOf(server.takeRequest(), server.takeRequest())
        assertEquals(listOf("80", "64"), requests.map { it.requestUrl!!.queryParameter("qn") })
        requests.forEach { request ->
            assertEquals("/x/player/playurl", request.requestUrl!!.encodedPath)
            assertEquals("1", request.requestUrl!!.queryParameter("try_look"))
        }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun anonymousFallbackContinuesToQn32WithoutDroppingTryLook() {
        server.enqueue(MockResponse().setBody("""{"code":-101,"message":"账号未登录"}"""))
        server.enqueue(MockResponse().setBody("""{"code":-101,"message":"账号未登录"}"""))
        server.enqueue(MockResponse().setBody(playUrlResponse(32)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        assertEquals(32, result.optJSONObject("data")!!.optInt("quality"))
        val requests = listOf(server.takeRequest(), server.takeRequest(), server.takeRequest())
        assertEquals(listOf("80", "64", "32"), requests.map { it.requestUrl!!.queryParameter("qn") })
        requests.forEach { request ->
            assertEquals("/x/player/playurl", request.requestUrl!!.encodedPath)
            assertEquals("1", request.requestUrl!!.queryParameter("try_look"))
        }
        assertEquals(3, server.requestCount)
    }

    @Test
    fun expiredSessionFallsBackToAnonymousPublicPlayback() {
        sessionCookie = "SESSDATA=expired"
        server.enqueue(MockResponse().setBody("""{"code":-101,"message":"账号未登录"}"""))
        server.enqueue(MockResponse().setBody(playUrlResponse(64)))

        val result = api.getPlayUrl(aid = 170001L, cid = 273713L, quality = 80)

        assertEquals(64, result.optJSONObject("data")!!.optInt("quality"))
        val authenticated = server.takeRequest()
        val anonymous = server.takeRequest()
        assertEquals("SESSDATA=expired", authenticated.getHeader("Cookie"))
        assertNull(authenticated.requestUrl!!.queryParameter("try_look"))
        assertNull(anonymous.getHeader("Cookie"))
        assertEquals("/x/player/playurl", anonymous.requestUrl!!.encodedPath)
        assertEquals("64", anonymous.requestUrl!!.queryParameter("qn"))
        assertEquals("1", anonymous.requestUrl!!.queryParameter("try_look"))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun voucherResponseAndAnonymousNavUseWbiCompatibilityFallback() {
        server.enqueue(MockResponse().setBody("""{"code":0,"data":{"v_voucher":"voucher-only"}}"""))
        server.enqueue(MockResponse().setBody(navResponse(-101, imgKey, subKey)))
        server.enqueue(MockResponse().setBody(playUrlResponse(80)))

        val result = api.getPlayUrl(
            aid = 170001L,
            cid = 273713L,
            quality = 80,
            bvid = "BV17x411w7KC"
        )

        assertEquals(80, result.optJSONObject("data")!!.optInt("quality"))
        val standard = server.takeRequest()
        val nav = server.takeRequest()
        val wbi = server.takeRequest()
        assertEquals("/x/player/playurl", standard.requestUrl!!.encodedPath)
        assertEquals("/x/web-interface/nav", nav.requestUrl!!.encodedPath)
        assertNull(nav.getHeader("Cookie"))
        assertEquals("/x/player/wbi/playurl", wbi.requestUrl!!.encodedPath)
        assertEquals("BV17x411w7KC", wbi.requestUrl!!.queryParameter("bvid"))
        assertTrue(wbi.requestUrl!!.queryParameter("w_rid").orEmpty().matches(Regex("[0-9a-f]{32}")))
        assertEquals(3, server.requestCount)
    }

    private fun navResponse(code: Int, img: String, sub: String): String =
        """{"code":$code,"message":"nav","data":{"isLogin":false,"wbi_img":{"img_url":"https://i0.hdslb.com/bfs/wbi/$img.png","sub_url":"https://i0.hdslb.com/bfs/wbi/$sub.png"}}}"""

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
