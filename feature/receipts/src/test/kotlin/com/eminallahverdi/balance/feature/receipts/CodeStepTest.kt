package com.eminallahverdi.balance.feature.receipts

import com.eminallahverdi.balance.core.data.ReceiptLookup
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CodeStepTest {
    @Test fun `a code that was read ends with the receipt, or with why there isn't one`() {
        assertThat(ReceiptLookup.Found(ByteArray(0)).codeStep()).isEqualTo(CodeStep.READING)
        assertThat(ReceiptLookup.Offline.codeStep()).isEqualTo(CodeStep.OFFLINE)
        assertThat(ReceiptLookup.NotFound.codeStep()).isEqualTo(CodeStep.NOT_YET)
        assertThat(ReceiptLookup.Refused.codeStep()).isEqualTo(CodeStep.REFUSED)
    }
}
