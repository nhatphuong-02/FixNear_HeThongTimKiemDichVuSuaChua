package com.example.fixnear.data

import com.example.fixnear.features.shared.operations.documentLineTitle
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentLabelsTest {
    @Test
    fun hidesGeneratedQuotePrefixAndIdentityPlaceholder() {
        assertEquals("Hạng mục sửa chữa", documentLineTitle("BG-43f367715c8b4a85 - Hạng mục 15"))
        assertEquals(
            "Thay pin điện thoại",
            documentLineTitle("BG-43f367715c8b4a85 - Thay pin điện thoại"),
        )
    }

    @Test
    fun keepsMeaningfulDescriptions() {
        assertEquals("Kiểm tra nguồn 12V", documentLineTitle("Kiểm tra nguồn 12V"))
        assertEquals("Hạng mục sửa chữa", documentLineTitle(""))
    }
}
