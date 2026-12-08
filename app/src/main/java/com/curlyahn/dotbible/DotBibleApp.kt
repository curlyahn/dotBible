package com.curlyahn.dotbible

import android.app.Application
import com.curlyahn.dotbible.data.Bible
import com.curlyahn.dotbible.data.Hymns
import com.curlyahn.dotbible.data.Memory
import com.curlyahn.dotbible.data.Photo
import com.curlyahn.dotbible.data.Store
import com.curlyahn.dotbible.play.Player

class DotBibleApp : Application() {
    val bible by lazy { Bible(this) }
    val store by lazy { Store(this) }
    val photo by lazy { Photo(this) }
    val hymns by lazy { Hymns(this) }
    val memory by lazy { Memory(this, bible) }
    val player by lazy { Player(this, bible, store) }
}
