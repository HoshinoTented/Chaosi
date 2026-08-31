package com.github.hoshinotented.com.github.hoshinotented.chaosi.check

import com.github.hoshinotented.com.github.hoshinotented.chaosi.VarId
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType
import kala.collection.mutable.MutableMap

class LocalContext(val context: MutableMap<VarId, HIRType> = MutableMap.create()) {
  fun put(id: VarId, type: HIRType) {
    val exists = context.put(id, type)
    if (exists.isDefined) {
      throw RuntimeException("Duplicated variable: $id")
    }
  }
  
  fun update(id: VarId, type: HIRType) {
    val exists = context.put(id, type)
    if (! exists.isDefined) {
      throw RuntimeException("Undefined variable: $id")
    }
  }
  
  operator fun get(id: VarId): HIRType {
    return context[id]
  }
  
  fun derive(): LocalContext {
    return LocalContext(MutableMap.from(context))
  }
}