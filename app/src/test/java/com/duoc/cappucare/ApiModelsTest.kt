package com.duoc.cappucare

import com.duoc.cappucare.data.ProductEntity
import com.duoc.cappucare.data.remote.ProductDto
import com.duoc.cappucare.data.remote.toDto
import com.duoc.cappucare.data.remote.toEntity
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe

class ApiModelsTest : DescribeSpec({

    val entity = ProductEntity(
        sku = "CAP-TST-001", name = "Test", category = "Fármacos", stock = 10, minStock = 2,
        location = "A-1", expiryDate = "12/2027", barcode = "123456", price = 1000,
        brand = "Marca", unit = "Cajas", imageUri = "content://foto"
    )

    describe("ProductEntity.toDto") {
        it("copia todos los campos y no envía la imagen local") {
            val dto = entity.toDto()
            dto.sku shouldBe "CAP-TST-001"
            dto.stock shouldBe 10
            dto.unit shouldBe "Cajas"
            dto.price shouldBe 1000
        }
    }

    describe("ProductDto.toEntity") {
        it("convierte y conserva la imagen local indicada") {
            val back = entity.toDto().toEntity(localImageUri = "content://foto")
            back shouldBe entity
        }
        it("sin imagen local deja imageUri en null") {
            ProductDto(sku = "X", name = "Y").toEntity().imageUri shouldBe null
        }
    }
})