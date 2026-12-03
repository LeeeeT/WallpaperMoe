package dev.leeeet.wallpapermoe.service

import dev.leeeet.wallpapermoe.source.Cover
import org.junit.Assert.assertEquals
import org.junit.Test

class CropTest {
    @Test
    fun `a center crop keeps the middle of a wide image`() {
        assertEquals(Area(550, 0, 1450, 2000), centerCrop(2000, 2000, 1080, 2400))
        assertEquals(Area(0, 200, 1000, 1800), centerCrop(1000, 2000, 1000, 1600))
    }

    @Test
    fun `a small image is never enlarged`() {
        assertEquals(Crop(500, 1000, Area(25, 0, 475, 1000)), coverCrop(500, 1000, 1080, 2400))
    }

    @Test
    fun `a large image is reduced until it just covers the screen`() {
        assertEquals(Crop(1200, 2400, Area(60, 0, 1140, 2400)), coverCrop(4000, 8000, 1080, 2400))
    }

    @Test
    fun `parallax starts at the first page and hides the extra width on the other side`() {
        assertEquals(Crop(4320, 2400, Area(1620, 0, 3240, 2400)), coverCrop(4320, 2400, 1080, 2400, extra = 0.5f))
        assertEquals(Crop(4320, 2400, Area(1080, 0, 2700, 2400)), coverCrop(4320, 2400, 1080, 2400, extra = 0.5f, rtl = true))
    }

    @Test
    fun `a download is only as wide as the screen needs and never wider than the original`() {
        val cover = Cover(1080, 2400)
        assertEquals(1200, cover.scaledWidth(4000, 8000))
        assertEquals(500, cover.scaledWidth(500, 1000))
        assertEquals(1080, cover.scaledWidth(0, 0))
    }
}
