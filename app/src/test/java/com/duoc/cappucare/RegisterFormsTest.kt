package com.duoc.cappucare

import com.duoc.cappucare.model.validateRegister
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe

class RegisterFormsTest : DescribeSpec({

    fun valido(
        name: String = "María Pérez",
        email: String = "maria@cappucare.com",
        phone: String = "+56 9 1234 5678",
        password: String = "clave123",
        confirm: String = "clave123",
        taken: Boolean = false
    ) = validateRegister(name, email, phone, password, confirm, taken)

    describe("formulario completo") {
        it("sin errores con datos válidos") { valido().hasErrors shouldBe false }
        it("el teléfono es opcional") { valido(phone = "").phone.shouldBeNull() }
        it("detecta varios errores a la vez") {
            val e = valido(name = "", email = "x", password = "", confirm = "")
            e.hasErrors shouldBe true
            e.name.shouldNotBeNull()
            e.email.shouldNotBeNull()
            e.password.shouldNotBeNull()
            e.confirm.shouldNotBeNull()
        }
    }

    describe("nombre") {
        it("vacío") { valido(name = "").name.shouldNotBeNull() }
        it("muy corto") { valido(name = "Al").name shouldBe "Escribe al menos 3 caracteres" }
        it("con números") { valido(name = "Ana 123").name shouldBe "Usa solo letras y espacios" }
        it("acepta tildes") { valido(name = "José Núñez").name.shouldBeNull() }
    }

    describe("correo") {
        it("vacío") { valido(email = "").email.shouldNotBeNull() }
        it("formato inválido") { valido(email = "maria@").email shouldBe "El correo no es válido" }
        it("ya registrado") { valido(taken = true).email shouldBe "Este correo ya está registrado" }
    }

    describe("teléfono") {
        it("con letras es inválido") { valido(phone = "abc12345").phone.shouldNotBeNull() }
        it("muy corto es inválido") { valido(phone = "123").phone.shouldNotBeNull() }
    }

    describe("contraseña") {
        it("vacía") { valido(password = "", confirm = "").password.shouldNotBeNull() }
        it("muy corta") { valido(password = "a1", confirm = "a1").password shouldBe "Mínimo 6 caracteres" }
        it("sin números") { valido(password = "abcdefg", confirm = "abcdefg").password shouldBe "Debe incluir letras y números" }
        it("sin letras") { valido(password = "1234567", confirm = "1234567").password shouldBe "Debe incluir letras y números" }
        it("la confirmación debe coincidir") { valido(confirm = "otra123").confirm shouldBe "Las contraseñas no coinciden" }
        it("la confirmación vacía da error") { valido(confirm = "").confirm.shouldNotBeNull() }
    }
})