package com.duoc.cappucare

import com.duoc.cappucare.model.UserRole
import com.duoc.cappucare.model.UserSession
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

class UserSessionTest : DescribeSpec({

    beforeEach { UserSession.logout() }

    describe("login") {
        it("acepta credenciales válidas y guarda el usuario") {
            val user = UserSession.login("admin@cappucare.com", "admin123")
            user?.role shouldBe UserRole.ADMINISTRADOR
            UserSession.currentUser shouldBe user
        }
        it("ignora mayúsculas y espacios en el correo") {
            UserSession.login("  FARMACIA@cappucare.com ", "farm123")?.role shouldBe UserRole.FARMACEUTICO
        }
        it("rechaza contraseña incorrecta") {
            UserSession.login("admin@cappucare.com", "mala").shouldBeNull()
            UserSession.currentUser.shouldBeNull()
        }
        it("rechaza correo inexistente") {
            UserSession.login("nadie@cappucare.com", "x").shouldBeNull()
        }
    }

    describe("logout") {
        it("limpia la sesión") {
            UserSession.login("bodega@cappucare.com", "bodega123")
            UserSession.logout()
            UserSession.currentUser.shouldBeNull()
        }
    }

    describe("permisos por rol") {
        it("sin sesión no tiene ningún permiso") {
            UserSession.canAddProducts() shouldBe false
            UserSession.canRegisterMovements() shouldBe false
            UserSession.canDeleteProducts() shouldBe false
        }
        it("administrador tiene todos") {
            UserSession.login("admin@cappucare.com", "admin123")
            UserSession.canAddProducts() shouldBe true
            UserSession.canRegisterMovements() shouldBe true
            UserSession.canDeleteProducts() shouldBe true
        }
        it("farmacéutico agrega y registra, pero no elimina") {
            UserSession.login("farmacia@cappucare.com", "farm123")
            UserSession.canAddProducts() shouldBe true
            UserSession.canRegisterMovements() shouldBe true
            UserSession.canDeleteProducts() shouldBe false
        }
        it("bodeguero solo registra movimientos") {
            UserSession.login("bodega@cappucare.com", "bodega123")
            UserSession.canAddProducts() shouldBe false
            UserSession.canRegisterMovements() shouldBe true
            UserSession.canDeleteProducts() shouldBe false
        }
        it("visitante es solo lectura") {
            UserSession.login("visita@cappucare.com", "visita123")
            UserSession.canAddProducts() shouldBe false
            UserSession.canRegisterMovements() shouldBe false
            UserSession.canDeleteProducts() shouldBe false
        }
    }
})