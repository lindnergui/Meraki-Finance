package com.meraki.financas.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportedBankCatalogTest {

    @Test
    fun `catalogo possui 29 instituicoes com ids unicos, pacotes unicos e grupo internacional`() {
        assertEquals(29, SupportedBankCatalog.ALL.size)
        val ids = SupportedBankCatalog.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size)

        val allPackages = SupportedBankCatalog.ALL.flatMap { it.packages }
        assertEquals(allPackages.size, allPackages.toSet().size)

        val categoriesPresent = SupportedBankCatalog.ALL.map { it.category }.toSet()
        assertEquals(BankCategory.entries.toSet(), categoriesPresent)

        val internationalBanks = SupportedBankCatalog.ALL.filter {
            it.category == BankCategory.INTERNATIONAL
        }
        assertEquals(8, internationalBanks.size)

        SupportedBankCatalog.ALL.forEach { bank ->
            assertTrue(bank.packages.isNotEmpty())
            bank.packages.forEach { pkg ->
                assertTrue("Pacote invalido no catalogo: $pkg", SupportedBankCatalog.isValidPackageName(pkg))
            }
        }
    }

    @Test
    fun `displayNameFor e isWalletPackage reconhecem bancos brasileiros, internacionais e carteiras`() {
        assertEquals("Banco Inter", SupportedBankCatalog.displayNameFor("br.com.intermedium"))
        assertEquals("C6 Bank", SupportedBankCatalog.displayNameFor("com.c6bank.app"))
        assertEquals("Wise", SupportedBankCatalog.displayNameFor("com.transferwise.android"))
        assertEquals("Revolut", SupportedBankCatalog.displayNameFor("com.revolut.revolut"))
        assertEquals("PayPal", SupportedBankCatalog.displayNameFor("com.paypal.android.p2pmobile"))
        assertEquals("N26", SupportedBankCatalog.displayNameFor("de.number26.android"))
        assertEquals("Monzo", SupportedBankCatalog.displayNameFor("co.uk.getmondo"))
        assertEquals("Chase", SupportedBankCatalog.displayNameFor("com.chase.sig.android"))
        assertEquals("Bank of America", SupportedBankCatalog.displayNameFor("com.infonow.bofa"))
        assertEquals("Citi", SupportedBankCatalog.displayNameFor("com.citi.citimobile"))
        assertEquals("Samsung Wallet", SupportedBankCatalog.displayNameFor(SupportedBankCatalog.SAMSUNG_WALLET_PACKAGE))
        assertEquals("com.custom.bank", SupportedBankCatalog.displayNameFor("com.custom.bank"))

        assertTrue(SupportedBankCatalog.isWalletPackage(SupportedBankCatalog.GOOGLE_WALLET_PACKAGE))
        assertTrue(SupportedBankCatalog.isWalletPackage(SupportedBankCatalog.SAMSUNG_WALLET_PACKAGE))
        assertFalse(SupportedBankCatalog.isWalletPackage("com.nu.production"))
        assertFalse(SupportedBankCatalog.isWalletPackage("com.transferwise.android"))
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
