package com.github.hoshinotented.com.github.hoshinotented.chaosi

import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRGlobal

@JvmInline
value class VarId(val id: Int)

class IdPool(private var nextAvailable: Int = 0) {
  fun next(): VarId {
    return VarId(nextAvailable ++)
  }
}

class GlobalVar(val name: Ident) {
//  lateinit var concrete: Function
  lateinit var core: HIRGlobal
}