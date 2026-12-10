package com.duoc.cappucare

import com.duoc.cappucare.model.validateChangePassword
import com.duoc.cappucare.model.validateProfile
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe

class ProfileFormsTest : DescribeSpec({

    describe("validateProfile") {
        it("sin errores con datos válidos") {
            validateProfile("María Pérez", "+56 9 1234 5678").hasErrors shouldBe false
        }
        it("el teléfono es opcional") { validateProfile("María Pérez", "").phone.shouldBeNull() }
        it("nombre vacío") { validateProfile("", "").name.shouldNotBeNull() }
        it("nombre con números") { validateProfile("Ana 123", "").name shouldBe "Usa solo letras y espacios" }
        it("teléfono inválido") { validateProfile("María Pérez", "abc").phone.shouldNotBeNull() }
    }

    describe("validateChangePassword") {
        it("sin errores con datos válidos") {
            validateChangePassword("vieja123", "nueva123", "nueva123").hasErrors shouldBe false
        }
        it("contraseña actual vacía") {
            validateChangePassword("", "nueva123", "nueva123").current.shouldNotBeNull()
        }
        it("nueva contraseña corta") {
            validateChangePassword("vieja123", "a1", "a1").password shouldBe "Mínimo 6 caracteres"
        }
        it("nueva igual a la actual") {
            validateChangePassword("clave123", "clave123", "clave123").password shouldBe "Debe ser distinta a la actual"
        }
        it("confirmación distinta") {
            validateChangePassword("vieja123", "nueva123", "otra123").confirm shouldBe "Las contraseñas no coinciden"
        }
    }
})