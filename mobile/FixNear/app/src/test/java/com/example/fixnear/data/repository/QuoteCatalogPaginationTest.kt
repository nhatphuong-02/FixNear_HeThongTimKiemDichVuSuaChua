package com.example.fixnear.data.repository

import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.data.dto.common.PagedResponse
import com.example.fixnear.data.repository.customer.catalog.*
import com.example.fixnear.data.repository.technician.quote.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Response

class QuoteCatalogPaginationTest {
    private fun page(number: Int, totalPages: Int, data: List<Int>) =
        Response.success(PagedResponse(number, 50, 100, totalPages, data))

    @Test
    fun collectsAllPagesAndFiltersInactiveEntries() = runBlocking {
        val calls = mutableListOf<Int>()
        val result =
            loadCatalogPages({ number ->
                calls.add(number)
                page(number, 2, listOf(number, -1))
            }) {
                it.takeIf { id -> id > 0 }
            }
        assertEquals(ApiResult.Success(listOf(1, 2)), result)
        assertEquals(listOf(1, 2), calls)
    }

    @Test
    fun emptyPageTerminatesEvenWithAnIncorrectTotalPageCount() = runBlocking {
        var calls = 0
        val result =
            loadCatalogPages({
                calls++
                page(it, 100, emptyList())
            }) {
                it
            }
        assertEquals(ApiResult.Success(emptyList<Int>()), result)
        assertEquals(1, calls)
    }

    @Test
    fun laterPageFailureDoesNotReturnPartialSuccess() = runBlocking {
        val result =
            loadCatalogPages({ number ->
                if (number == 1) page(1, 2, listOf(1))
                else Response.error(500, ResponseBody.create(null, "failure"))
            }) {
                it
            }
        assertTrue(result is ApiResult.Failure)
    }

    @Test
    fun cancellationPropagatesOutOfPagination() = runBlocking {
        try {
            loadCatalogPages<Int, Int>({ throw CancellationException("closed") }) { it }
            fail("Expected cancellation")
        } catch (expected: CancellationException) {
            assertEquals("closed", expected.message)
        }
    }
}
