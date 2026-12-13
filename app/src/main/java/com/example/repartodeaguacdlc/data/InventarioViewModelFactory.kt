package com.example.repartodeaguacdlc.data

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.repartodeaguacdlc.repository.InventarioActualRepository
import com.example.repartodeaguacdlc.repository.InventarioRepositoryRoom
import com.example.repartodeaguacdlc.repository.ProductosRepositoryRoom
import com.example.repartodeaguacdlc.repository.VentasRepositoryRoom
import com.example.repartodeaguacdlc.viewmodel.InventarioViewModel

class InventarioViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InventarioViewModel::class.java)) {
            val database = AppDatabase.getDatabase(context)
            val invRepo = InventarioRepositoryRoom(database.inventarioDao(), context.applicationContext)
            val ventasRepo = VentasRepositoryRoom(database.ventasDao(), database.clientesDao(), context.applicationContext)
            val prodRepo = ProductosRepositoryRoom(database.productosDao())
            val invActualRepo = InventarioActualRepository(database.inventarioActualDao(), context.applicationContext)

            @Suppress("UNCHECKED_CAST")
            return InventarioViewModel(invRepo, ventasRepo, prodRepo, invActualRepo) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
