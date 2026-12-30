package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.AdminRepository
import com.example.data.firestore.userFacingFirestoreMessage
import com.example.data.model.AdminShopDetail
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel for the owner-only read-only Admin Panel.
 * Instantiated ONLY when the signed-in Firebase user matches the verified owner email.
 */
class AdminViewModel(
    private val adminRepository: AdminRepository
) : ViewModel() {

    val usersState: StateFlow<UiState<List<UserAccount>>> = adminRepository
        .observeAllUsers()
        .map<List<UserAccount>, UiState<List<UserAccount>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).userFacingFirestoreMessage("Could not load users.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _selectedShopDetail = MutableStateFlow<UiState<AdminShopDetail>?>(null)
    val selectedShopDetail: StateFlow<UiState<AdminShopDetail>?> = _selectedShopDetail.asStateFlow()

    fun openShopDetail(user: UserAccount) {
        viewModelScope.launch {
            _selectedShopDetail.value = UiState.Loading
            adminRepository.fetchAdminShopDetail(user)
                .onSuccess { detail ->
                    _selectedShopDetail.value = UiState.Success(detail)
                }
                .onFailure { err ->
                    _selectedShopDetail.value = UiState.Error(
                        err.userFacingFirestoreMessage("Could not load store details.")
                    )
                }
        }
    }

    fun dismissShopDetail() {
        _selectedShopDetail.value = null
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
