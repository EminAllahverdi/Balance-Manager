package com.eminallahverdi.balance.feature.receipts

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ShrinkByTest {
    @Test fun `an ordinary photo, or a long screenshot, is opened as it is`() {
        assertThat(shrinkBy(4000, 3000)).isEqualTo(1)
        assertThat(shrinkBy(1080, 20_000)).isEqualTo(1)
    }

    @Test fun `a very large photo is halved until it fits`() {
        assertThat(shrinkBy(8000, 6000)).isEqualTo(2)
        assertThat(shrinkBy(16_320, 12_240)).isEqualTo(4)
    }

    @Test fun `a file that isn't a picture has no size to divide`() {
        assertThat(shrinkBy(-1, -1)).isEqualTo(1)
    }
}
