package com.example.fixnear.features.customer.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.fixnear.core.network.ApiResult
import com.example.fixnear.data.dto.catalog.CustomerServiceItem
import com.example.fixnear.data.dto.catalog.ServiceCategoryItem
import com.example.fixnear.data.repository.customer.catalog.CatalogRepository
import com.example.fixnear.features.customer.billing.*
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CatalogUiState(
    val categories: List<ServiceCategoryItem> = emptyList(),
    val services: List<CustomerServiceItem> = emptyList(),
    val categoriesLoading: Boolean = true,
    val servicesLoading: Boolean = true,
    val categoryError: String? = null,
    val serviceError: String? = null,
)

/** Survives rotation; each endpoint can succeed or fail independently. */
class CatalogViewModel(private val repository: CatalogRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(CatalogUiState())
    val state = mutableState.asStateFlow()
    private var loadJob: Job? = null

    init {
        reload()
    }

    fun reload() {
        if (loadJob?.isActive == true) return
        mutableState.update {
            it.copy(
                categoriesLoading = true,
                servicesLoading = true,
                categoryError = null,
                serviceError = null,
            )
        }
        loadJob =
            viewModelScope.launch {
                launch {
                    when (val result = repository.categories()) {
                        is ApiResult.Success ->
                            mutableState.update {
                                it.copy(categories = result.data, categoriesLoading = false)
                            }
                        is ApiResult.Failure ->
                            mutableState.update {
                                it.copy(categoryError = result.message, categoriesLoading = false)
                            }
                    }
                }
                launch {
                    when (val result = repository.services()) {
                        is ApiResult.Success ->
                            mutableState.update {
                                it.copy(services = result.data, servicesLoading = false)
                            }
                        is ApiResult.Failure ->
                            mutableState.update {
                                it.copy(serviceError = result.message, servicesLoading = false)
                            }
                    }
                }
            }
    }

    class Factory(private val repository: CatalogRepository) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(CatalogViewModel::class.java))
            @Suppress("UNCHECKED_CAST")
            return CatalogViewModel(repository) as T
        }
    }
}
