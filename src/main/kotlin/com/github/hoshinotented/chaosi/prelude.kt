package com.github.hoshinotented.com.github.hoshinotented.chaosi

import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRBuiltin
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRGlobal
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRParameter
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRValue
import kala.collection.immutable.ImmutableSeq
import kala.collection.mutable.MutableMap

class Prelude(val pool: IdPool) {
  val env: MutableMap<Ident, GlobalVar> = MutableMap.create()
  
  private fun param(name: String, ty: HIRType.Determined): HIRParameter {
    return HIRParameter(
      pool.next(),
      Ident(name),
      ty
    )
  }
  
  val fnPrint = object : HIRBuiltin("print") {
    override val parameters: ImmutableSeq<HIRParameter> = ImmutableSeq.of(
      param("o", HIRType.Any)
    )
    
    override val returnType: HIRType.Determined = HIRType.Unit
    
    override fun call(args: ImmutableSeq<HIRValue>): HIRValue {
      assert(args.size() == 1)
      
      println(args[0].toDoc().debugRender())
      
      return HIRValue.Unit
    }
  }
  
  val fnIf = object : HIRBuiltin("if") {
    override val parameters: ImmutableSeq<HIRParameter> = ImmutableSeq.of(
      param("b", HIRType.Bool),
      param("t", HIRType.Any),
      param("f", HIRType.Any),
    )
    
    override val returnType: HIRType.Determined = HIRType.Any
    
    override fun call(args: ImmutableSeq<HIRValue>): HIRValue {
      assert(args.size() == 3)
      val b = args[0] as HIRValue.Bool
      val t = args[1]
      val f = args[2]
      
      return if (b.value) {
        t
      } else {
        f
      }
    }
  }
  
  private fun add(g: HIRGlobal) {
    env[g.ref.name] = g.ref
  }
  
  fun init(): MutableMap<Ident, GlobalVar> {
    add(fnPrint)
    add(fnIf)
    
    return env
  }
}