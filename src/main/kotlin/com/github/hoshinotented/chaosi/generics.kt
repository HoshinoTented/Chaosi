package com.github.hoshinotented.com.github.hoshinotented.chaosi

import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRGlobal
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType

@JvmInline
value class VarId(val id: Int)

@JvmInline
value class FunId(val id: Int)

class IdPool(private var nextAvailable: Int = 0) {
  fun next(): Int {
    return nextAvailable ++
  }
}

/**
 * @param id only used for pretty print
 */
class GlobalVar(val name: Ident, val id: FunId) {
//  lateinit var concrete: Function
  // initialized during statement checking, before body is checked
  lateinit var returnType: HIRType.Determined
  // initialize during statement checking, after body is checked
  lateinit var core: HIRGlobal
}