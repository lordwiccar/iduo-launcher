package media.whitewhale.iduo

import org.junit.Assert.assertEquals
import org.junit.Test

class MonochromeIconTest {
    private val side = 24
    private val clear = 0x00000000
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val red = 0xFFE53935.toInt()

    /** A picture of [outer] with a square of [inner] in its middle third and [ring] around its edge. */
    private fun picture(outer: Int, inner: Int, ring: Int = outer) = IntArray(side * side) { index ->
        val x = index % side
        val y = index / side
        when {
            x in side / 3 until side * 2 / 3 && y in side / 3 until side * 2 / 3 -> inner
            x == 0 || y == 0 || x == side - 1 || y == side - 1 -> ring
            else -> outer
        }
    }
    private val middle = side / 2 * side + side / 2
    private val beside = side / 4 * side + side / 4

    @Test fun aGlyphInOneColourKeepsItsWholeOutline() {
        val alphas = monochromeAlphas(picture(clear, white))
        assertEquals(255, alphas[middle])
        assertEquals(0, alphas[beside])
        assertEquals(255, monochromeAlphas(picture(clear, black))[middle])
    }

    @Test fun aPictureWithItsOwnBackgroundLosesTheBackground() {
        // A dark logo on a white background: the logo gets the ink, not the background.
        val alphas = monochromeAlphas(picture(white, black))
        assertEquals(0, alphas[beside])
        assertEquals(255, alphas[middle])
        // The same for a light logo on a dark background.
        val inverse = monochromeAlphas(picture(black, white))
        assertEquals(0, inverse[beside])
        assertEquals(255, inverse[middle])
    }

    @Test fun shapesInsideAColouredLogoStayApart() {
        // A red disc with a white mark, on a transparent background.
        val alphas = monochromeAlphas(picture(red, white, ring = clear))
        assertEquals(255, alphas[middle])
        val disc = alphas[beside]
        assert(disc in 60..140) { "The darker disc keeps a lighter outline, got $disc" }
        assertEquals(0, alphas[0])
    }
}
