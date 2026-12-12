package com.duoc.cappucare

import com.duoc.cappucare.model.AppUser
import com.duoc.cappucare.model.UserRole
import com.duoc.cappucare.model.UserSession
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

class UserSessionTest : DescribeSpec({

    fun user(role: UserRole) = AppUser("Test", "test@cappucare.com", role, "Cargo")

    beforeEach { UserSession.logout() }

    describe("sesión") {
        it("start guarda el usuario y logout lo limpia") {
            val u = user(UserRole.BODEGUERO)
            UserSession.start(u)
            UserSession.currentUser shouldBe u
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
            UserSession.start(user(UserRole.ADMINISTRADOR))
            UserSession.canAddProducts() shouldBe true
            UserSession.canRegisterMovements() shouldBe true
            UserSession.canDeleteProducts() shouldBe true
        }
        it("farmacéutico agrega y registra, pero no elimina") {
            UserSession.start(user(UserRole.FARMACEUTICO))
            UserSession.canAddProducts() shouldBe true
            UserSession.canRegisterMovements() shouldBe true
            UserSession.canDeleteProducts() shouldBe false
        }
        it("bodeguero solo registra movimientos") {
            UserSession.start(user(UserRole.BODEGUERO))
            UserSession.canAddProducts() shouldBe false
            UserSession.canRegisterMovements() shouldBe true
            UserSession.canDeleteProducts() shouldBe false
        }
        it("visitante es solo lectura") {
            UserSession.start(user(UserRole.VISITANTE))
            UserSession.canAddProducts() shouldBe false
            UserSession.canRegisterMovements() shouldBe false
            UserSession.canDeleteProducts() shouldBe false
        }
    }
})