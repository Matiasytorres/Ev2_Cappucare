package com.duoc.cappucare

import com.duoc.cappucare.model.PasswordHasher
import com.duoc.cappucare.model.validateLogin
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class AuthFormsTest : DescribeSpec({

    describe("PasswordHasher") {
        it("genera siempre el mismo hash para la misma contraseña") {
            PasswordHasher.hash("admin123") shouldBe PasswordHasher.hash("admin123")
        }
        it("genera hashes distintos para contraseñas distintas") {
            PasswordHasher.hash("admin123") shouldNotBe PasswordHasher.hash("admin124")
        }
        it("no devuelve la contraseña en texto plano") {
            PasswordHasher.hash("admin123") shouldNotBe "admin123"
            PasswordHasher.hash("admin123").length shouldBe 64
        }
    }

    describe("validateLogin") {
        it("sin errores con datos válidos") {
            validateLogin("admin@cappucare.com", "admin123").hasErrors shouldBe false
        }
        it("correo vacío") {
            validateLogin("", "x").email.shouldNotBeNull()
        }
        it("correo con formato inválido") {
            validateLogin("no-es-correo", "x").email shouldBe "El correo no es válido"
        }
        it("contraseña vacía") {
            val e = validateLogin("admin@cappucare.com", "")
            e.password.shouldNotBeNull()
            e.email.shouldBeNull()
        }
    }
})