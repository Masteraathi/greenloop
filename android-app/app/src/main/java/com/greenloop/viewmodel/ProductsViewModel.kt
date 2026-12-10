package com.greenloop.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.greenloop.data.model.MyProductDto
import com.greenloop.data.repository.GreenLoopRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProductsViewModel @Inject constructor(
    private val repo: GreenLoopRepository,
) : ViewModel() {
    private val _products = MutableStateFlow<List<MyProductDto>>(emptyList())
    val products: StateFlow<List<MyProductDto>> = _products.asStateFlow()

    fun load() {
        viewModelScope.launch {
            runCatching { repo.getMyProducts() }
                .onSuccess { _products.value = it }
        }
    }
}
