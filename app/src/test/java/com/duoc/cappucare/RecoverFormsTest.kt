package com.duoc.cappucare

import com.duoc.cappucare.model.validateRecoverEmail
import com.duoc.cappucare.model.validateReset
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe

class RecoverFormsTest : DescribeSpec({

    describe("validateRecoverEmail") {
        it("válido") { validateRecoverEmail("a@cappucare.com").shouldBeNull() }
        it("vacío") { validateRecoverEmail("").shouldNotBeNull() }
        it("formato inválido") { validateRecoverEmail("a@").shouldBe("El correo no es válido") }
    }

    describe("validateReset") {
        fun reset(code: String = "123456", pass: String = "nueva123", confirm: String = "nueva123") =
            validateReset(code, "123456", pass, confirm)

        it("sin errores con datos válidos") { reset().hasErrors shouldBe false }
        it("código vacío") { reset(code = "").code.shouldNotBeNull() }
        it("código con menos de 6 dígitos") { reset(code = "123").code shouldBe "El código tiene 6 dígitos" }
        it("código con letras") { reset(code = "12a456").code shouldBe "El código tiene 6 dígitos" }
        it("código incorrecto") { reset(code = "654321").code shouldBe "Código incorrecto" }
        it("contraseña corta") { reset(pass = "a1", confirm = "a1").password shouldBe "Mínimo 6 caracteres" }
        it("contraseña sin números") { reset(pass = "abcdefg", confirm = "abcdefg").password.shouldNotBeNull() }
        it("confirmación distinta") { reset(confirm = "otra123").confirm shouldBe "Las contraseñas no coinciden" }
    }
})