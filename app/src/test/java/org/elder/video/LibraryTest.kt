package org.elder.video

import org.junit.Assert.*
import org.junit.Test

class LibraryTest {
    @Test fun featureRespectsFolderAndResumeState() {
        val a = Clip(1,"A","a.mp4",100,10,1)
        val b = a.copy(id=2)
        val items = listOf(a,b)
        assertEquals(b, featuredClip(items,2) { 50 })
        assertEquals(a, featuredClip(items,2) { if (it == b) 0 else 40 })
        assertEquals(b, featuredClip(items,3) { if (it == b) 25 else 0 })
        assertEquals(a, featuredClip(items,3) { 0 })
    }
    @Test fun extensions() {
        listOf("MP4","MKV","avi","mov","WebM").forEach { assertTrue(visible("Movies","a.$it")) }
        assertFalse(visible("Movies","a.txt"))
    }
    @Test fun skipFolders() {
        listOf("Android/data","A/CACHE/B","system",".hidden","tmp").forEach {
            assertFalse(visible(it,"a.mp4"))
        }
    }
    @Test fun groupAndFilter() {
        val a = Clip(1,"A","02.mp4",10,200,1)
        val b = a.copy(folder="B")
        val c = a.copy(name="01.mp4")
        assertEquals(listOf(c,a,b),library(listOf(a,b,c),""))
        assertEquals(listOf(b),library(listOf(a,b,c),"B"))
        assertTrue(library(listOf(a),"C").isEmpty())
    }
    @Test fun progress() {
        assertEquals(0L,bookmark(99,99))
        assertEquals(10L,bookmark(10,-1))
        assertEquals(42L,bookmark(42,99))
    }
    @Test fun display() {
        assertEquals("1:01:01",clock(3661000))
        assertEquals("未知",clock(-1))
    }
}
