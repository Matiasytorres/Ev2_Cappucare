package com.duoc.cappucare.model

import com.duoc.cappucare.data.MovementType

// Clase base
abstract class MovementOperation {
    abstract fun newStock(current: Int, quantity: Int): Int

    companion object {
        fun from(type: MovementType): MovementOperation = when (type) {
            MovementType.INGRESO -> Entry()
            MovementType.SALIDA -> Exit()
        }
    }
}

// Herencia: cada clase define su propio cálculo
class Entry : MovementOperation() {
    override fun newStock(current: Int, quantity: Int) = current + quantity
}

class Exit : MovementOperation() {
    override fun newStock(current: Int, quantity: Int) = current - quantity
}
