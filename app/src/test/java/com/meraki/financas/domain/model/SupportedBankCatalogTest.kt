package com.meraki.financas.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportedBankCatalogTest {

    @Test
    fun `catalogo possui 21 instituicoes com ids unicos e pacotes validos`() {
        assertEquals(21, SupportedBankCatalog.ALL.size)
        val ids = SupportedBankCatalog.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size)

        val categoriesPresent = SupportedBankCatalog.ALL.map { it.category }.toSet()
        assertEquals(BankCategory.entries.toSet(), categoriesPresent)

        SupportedBankCatalog.ALL.forEach { bank ->
            assertTrue(bank.packages.isNotEmpty())
            bank.packages.forEach { pkg ->
                assertTrue("Pacote invalido no catalogo: $pkg", SupportedBankCatalog.isValidPackageName(pkg))
            }
        }
    }

    @Test
    fun `displayNameFor e isWalletPackage reconhecem bancos e carteiras brasileiras`() {
        assertEquals("Banco Inter", SupportedBankCatalog.displayNameFor("br.com.intermedium"))
        assertEquals("C6 Bank", SupportedBankCatalog.displayNameFor("com.c6bank.app"))
        assertEquals("Samsung Wallet", SupportedBankCatalog.displayNameFor(SupportedBankCatalog.SAMSUNG_WALLET_PACKAGE))
        assertEquals("com.custom.bank", SupportedBankCatalog.displayNameFor("com.custom.bank"))

        assertTrue(SupportedBankCatalog.isWalletPackage(SupportedBankCatalog.GOOGLE_WALLET_PACKAGE))
        assertTrue(SupportedBankCatalog.isWalletPackage(SupportedBankCatalog.SAMSUNG_WALLET_PACKAGE))
        assertFalse(SupportedBankCatalog.isWalletPackage("com.nu.production"))
    }

    @Test
    fun `isValidPackageName valida formato de package Android`() {
        assertTrue(SupportedBankCatalog.isValidPackageName("br.com.intermedium"))
        assertTrue(SupportedBankCatalog.isValidPackageName("com.nu.production"))
        assertFalse(SupportedBankCatalog.isValidPackageName(""))
        assertFalse(SupportedBankCatalog.isValidPackageName("nubank"))
        assertFalse(SupportedBankCatalog.isValidPackageName("com.banco app"))
        assertFalse(SupportedBankCatalog.isValidPackageName("123.banco.app"))
    }
}
