package net.matasar.keyboard

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.matasar.keyboard.ui.Dimens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LowercaseScaleTest {
    @Test fun offsetFollowsRenderedSizeAcrossFontScales() {
        for (height in listOf(26.dp, 36.8.dp, 41.4.dp, 46.dp, 56.dp)) {
            val size = Dimens.plainGlyphSize(height)
            val standard = Dimens.lowercaseOffsetPx(size, Density(3f, 1f))
            for (scale in listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 2f)) {
                val density = Density(3f, scale)
                val offset = Dimens.lowercaseOffsetPx(size, density)
                val renderedPx = with(density) { size.toPx() }
                assertEquals(-renderedPx / 13f, offset.toFloat(), 0.501f)
                if (scale >= 1.5f) assertTrue(offset < standard)
            }
        }
    }
}
