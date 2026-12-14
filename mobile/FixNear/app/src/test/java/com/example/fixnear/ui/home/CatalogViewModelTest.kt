package com.example.fixnear.ui.home

import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.data.dto.catalog.CustomerServiceItem
import com.example.fixnear.data.dto.catalog.ServiceCategoryItem
import com.example.fixnear.data.repository.customer.catalog.CatalogRepository
import com.example.fixnear.features.customer.billing.*
import com.example.fixnear.features.customer.catalog.*
import com.example.fixnear.features.customer.chat.*
import com.example.fixnear.features.customer.discovery.*
import com.example.fixnear.features.customer.home.*
import com.example.fixnear.features.customer.notification.*
import com.example.fixnear.features.customer.quote.*
import com.example.fixnear.features.customer.repair.*
import com.example.fixnear.features.customer.review.*
import com.example.fixnear.features.customer.schedule.*
import com.example.fixnear.features.customer.shop.*
import com.example.fixnear.features.shared.chat.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    private class FakeRepository : CatalogRepository {
        var categoryResult: ApiResult<List<ServiceCategoryItem>> = ApiResult.Success(emptyList())
        var serviceResult: ApiResult<List<CustomerServiceItem>> = ApiResult.Success(emptyList())
        var calls = 0

        override suspend fun categories(): ApiResult<List<ServiceCategoryItem>> {
            calls++
            return categoryResult
        }

        override suspend fun services() = serviceResult
    }

    @Test
    fun successfulLoadPublishesDataAndStopsLoading() =
        runTest(dispatcher) {
            val repository =
                FakeRepository().apply {
                    serviceResult =
                        ApiResult.Success(
                            listOf(CustomerServiceItem(1, 2, "Điện lạnh", "Điều hòa", null))
                        )
                }
            val viewModel = CatalogViewModel(repository)
            assertTrue(viewModel.state.value.servicesLoading)
            advanceUntilIdle()
            assertEquals(1, viewModel.state.value.services.size)
            assertFalse(viewModel.state.value.servicesLoading)
            assertFalse(viewModel.state.value.categoriesLoading)
        }

    @Test
    fun categoryFailureDoesNotHideSuccessfulServices() =
        runTest(dispatcher) {
            val repository =
                FakeRepository().apply { categoryResult = ApiResult.Failure("offline") }
            val viewModel = CatalogViewModel(repository)
            advanceUntilIdle()
            assertEquals("offline", viewModel.state.value.categoryError)
            assertNull(viewModel.state.value.serviceError)
            assertFalse(viewModel.state.value.servicesLoading)
        }

    @Test
    fun retryClearsErrorsAndLoadsAgain() =
        runTest(dispatcher) {
            val repository = FakeRepository().apply { serviceResult = ApiResult.Failure("offline") }
            val viewModel = CatalogViewModel(repository)
            advanceUntilIdle()
            assertEquals("offline", viewModel.state.value.serviceError)
            repository.serviceResult = ApiResult.Success(emptyList())
            viewModel.reload()
            assertNull(viewModel.state.value.serviceError)
            assertTrue(viewModel.state.value.servicesLoading)
            advanceUntilIdle()
            assertFalse(viewModel.state.value.servicesLoading)
            assertEquals(2, repository.calls)
        }

    @Test
    fun repeatedRetryDuringLoadDoesNotDuplicateRequests() =
        runTest(dispatcher) {
            val repository = FakeRepository()
            val viewModel = CatalogViewModel(repository)
            repeat(5) { viewModel.reload() }
            advanceUntilIdle()
            assertEquals(1, repository.calls)
        }
}
