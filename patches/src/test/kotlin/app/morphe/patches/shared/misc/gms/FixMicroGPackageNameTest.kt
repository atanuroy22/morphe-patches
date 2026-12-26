package app.morphe.patches.shared.misc.gms

import kotlin.test.Test
import kotlin.test.assertEquals

class FixMicroGPackageNameTest {
    private val youtube = "com.google.android.youtube"
    private val music = "com.google.android.apps.youtube.music"

    @Test
    fun packageNameIsUnchanged() {
        assertEquals("whatever.clone", fixMicroGPackageName("whatever.clone", youtube))
        assertEquals("whatever.clone", fixMicroGPackageName("whatever.clone", music))
        assertEquals("com.google.android.apps.youtube.kids", fixMicroGPackageName("com.google.android.apps.youtube.kids", youtube))
        assertEquals("app.revanced.android.apps.youtube.music", fixMicroGPackageName("app.revanced.android.apps.youtube.music", music))
        assertEquals(youtube, fixMicroGPackageName(youtube, youtube))
        assertEquals(music, fixMicroGPackageName(music, music))
    }
}
