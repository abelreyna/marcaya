package com.juanreyna.registrotiempo.ui.ajustes

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.juanreyna.registrotiempo.data.repository.EstadoCompra
import com.juanreyna.registrotiempo.data.repository.FirestoreRepository
import com.juanreyna.registrotiempo.data.repository.PlanPremium
import com.juanreyna.registrotiempo.data.repository.SuscripcionRepository
import com.juanreyna.registrotiempo.domain.model.Empresa
import com.juanreyna.registrotiempo.domain.model.Rol
import com.juanreyna.registrotiempo.domain.model.Usuario
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PremiumViewModel @Inject constructor(
    private val repo: FirestoreRepository,
    private val suscripcion: SuscripcionRepository
) : ViewModel() {

    private val uid = MutableStateFlow<String?>(null)
    val usuario: StateFlow<Usuario?> = uid.filterNotNull().flatMapLatest { repo.observarUsuario(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val empresa: StateFlow<Empresa?> = usuario.filterNotNull()
        .flatMapLatest { if (it.adminId.isBlank()) flowOf(null) else repo.observarEmpresa(it.adminId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val planes: StateFlow<List<PlanPremium>> = suscripcion.planes
    val compra: StateFlow<EstadoCompra> = suscripcion.compra

    fun iniciar(uidActual: String) {
        if (uid.value == uidActual) return
        uid.value = uidActual
        viewModelScope.launch {
            runCatching { suscripcion.cargarPlanes() }
            val u = runCatching { repo.obtenerUsuario(uidActual) }.getOrNull()
            if (u?.rol == Rol.ADMINISTRADOR && u.adminId.isNotBlank()) runCatching { suscripcion.verificar(u.adminId) }
        }
    }

    fun comprar(activity: Activity, plan: PlanPremium) {
        val u = usuario.value ?: return
        if (u.rol != Rol.ADMINISTRADOR) return
        suscripcion.comprar(activity, u.adminId, plan)
    }

    fun limpiar() = suscripcion.limpiarEstado()
}
