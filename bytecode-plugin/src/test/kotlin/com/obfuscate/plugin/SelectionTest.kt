package com.obfuscate.plugin

import kotlin.test.Test
import kotlin.test.assertEquals

class SelectionTest {

    private fun selected(name: String, classes: List<String> = emptyList(), packages: List<String> = emptyList()) =
        select(name, EncryptMode.SELECTED_ONLY, classes, packages, emptyList(), emptyList())

    private fun whole(name: String) =
        select(name, EncryptMode.WHOLE_APP, emptyList(), emptyList(), listOf("BuildConfig", "R"), listOf("com.google."))

    @Test
    fun `a class stands for its nested classes`() {
        val classes = listOf("a.Login")
        for (name in listOf("a.Login", "a.Login$1", "a.Login\$open$1$2")) assertEquals(Selection.YES, selected(name, classes))
        assertEquals(Selection.IF_ANNOTATED, selected("a.LoginHelper", classes))
        assertEquals(Selection.YES, selected("a.Login$1", listOf("Login")))
    }

    @Test
    fun `a package ends at a dot`() {
        assertEquals(Selection.YES, selected("a.ui.b.C", packages = listOf("a.ui")))
        assertEquals(Selection.IF_ANNOTATED, selected("a.uikit.C", packages = listOf("a.ui")))
    }

    @Test
    fun `whole app leaves out only what is named`() {
        assertEquals(Selection.NO, whole("a.R\$string"))
        assertEquals(Selection.NO, whole("a.BuildConfig"))
        assertEquals(Selection.NO, whole("com.google.x.Y"))
        assertEquals(Selection.YES, whole("a.ServerR"))
        assertEquals(Selection.NO, whole("com.obfuscate.runtime.StringDeobfuscator"))
    }
}
