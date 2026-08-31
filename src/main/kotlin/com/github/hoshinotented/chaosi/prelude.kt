package com.github.hoshinotented.com.github.hoshinotented.chaosi

import com.github.hoshinotented.com.github.hoshinotented.chaosi.check.GlobalContext
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRBuiltin
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRGlobal
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRParameter
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRValue
import kala.collection.immutable.ImmutableSeq
import kala.collection.mutable.MutableMap
import kala.collection.mutable.MutableSet

class Prelude(val idPool: IdPool, val fnPool: IdPool) {
  val globalCtx = GlobalContext()
  
  private fun param(name: String, ty: HIRType.Determined): HIRParameter {
    return HIRParameter(
      VarId(idPool.next()),
      Ident(name),
      ty
    )
  }
  
  fun nextFun(): FunId {
    return FunId(fnPool.next())
  }
  
  val fnPrint = object : HIRBuiltin("print", nextFun(), HIRType.Unit) {
    override val parameters: ImmutableSeq<HIRParameter> = ImmutableSeq.of(
      param("o", HIRType.Any)
    )
    
    override fun call(args: ImmutableSeq<HIRValue>): HIRValue {
      assert(args.size() == 1)
      
      println(args[0].toDoc().debugRender())
      
      return HIRValue.Unit
    }
  }
  
  val fnIf = object : HIRBuiltin("if", nextFun(), HIRType.Any) {
    override val parameters: ImmutableSeq<HIRParameter> = ImmutableSeq.of(
      param("b", HIRType.Bool),
      param("t", HIRType.Any),
      param("f", HIRType.Any),
    )
    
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
  
  val fnAdd = object : HIRBuiltin("add", nextFun(), HIRType.Integer) {
    override val parameters: ImmutableSeq<HIRParameter> = ImmutableSeq.of(
      param("a", HIRType.Integer),
      param("b", HIRType.Integer),
    )
    
    override fun call(args: ImmutableSeq<HIRValue>): HIRValue {
      assert(args.size() == 2)
      val a = args[0] as HIRValue.Integer
      val b = args[1] as HIRValue.Integer
      
      return HIRValue.Integer(a.value + b.value)
    }
  }
  
  private fun add(g: HIRGlobal) {
    globalCtx.add(g.parameters, g.ref)
  }
  
  fun init(): MutableSet<Ident> {
    add(fnPrint)
    add(fnIf)
    add(fnAdd)
    
    return globalCtx.resolveContext()
  }
}