package media.whitewhale.iduo

import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperCropTest {
    @Test fun anImageThatOnlyJustCoversTheScreenIsCentred() {
        // Rounding draws this image 903.99994 wide on a screen 904 wide; that once threw.
        val screen = Size(904f, 2316f)
        val (offset, drawn) = WallpaperCrop(centerX = .2f, centerY = .5f).placement(Size(647f, 1920f), screen)
        assertEquals(screen.width, drawn.width, .01f)
        assertEquals(0f, offset.x, .01f)
    }

    @Test fun aWiderImageStillMovesWithinTheScreen() {
        val screen = Size(904f, 2316f)
        val image = Size(4032f, 3024f)
        val (left, drawn) = WallpaperCrop(centerX = 0f).placement(image, screen)
        assertEquals(0f, left.x, .01f)
        val (right, _) = WallpaperCrop(centerX = 1f).placement(image, screen)
        assertEquals(screen.width - drawn.width, right.x, .01f)
    }
}
