package com.github.hoshinotented.com.github.hoshinotented.chaosi.check

import com.github.hoshinotented.com.github.hoshinotented.chaosi.VarId
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Expr
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Function
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.LocalRef
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Statement
import kala.collection.immutable.ImmutableSeq
import kala.collection.mutable.MutableMap
import kala.collection.mutable.MutableSet

typealias LocalResolveCtx = MutableMap<Ident, MutableSet<VarId>>

class ExprResolver(
  val global: MutableSet<Ident>,
  val local: LocalResolveCtx
) {
  fun resolve(e: Expr): Expr {
    return when (e) {
      is Expr.App -> {
        if (! global.contains(e.f)) {
          throw RuntimeException("Unknown global: ${e.f}")
        }
        
        val args = e.args.map { resolve(it) }
        e.copy(args = args)
      }
      is Expr.CheckType -> e.copy(ref = resolve(e.ref))
      is Expr.Ref -> Expr.Ref(resolve(e.ref))
      is Expr.Tuple -> {
        val vs = e.values.map { resolve(it) }
        Expr.Tuple(vs)
      }
      
      is Expr.Bool, is Expr.Integer, is Expr.Str -> e
    }
  }
  
  fun resolve(ref: LocalRef): LocalRef {
    if (ref !is LocalRef.Raw) {
      throw RuntimeException("Already resolved")
    }
    
    val resolved = local.getOrNull(ref.ident)
      ?: throw RuntimeException("Unknown symbol: ${ref.ident}")
    
    return LocalRef.Resolved(resolved.toSeq())
  }
}

class ProgramResolver(val global: MutableSet<Ident> = MutableSet.create()) {
  fun resolve(
    local: LocalResolveCtx,
    stmts: ImmutableSeq<Statement>
  ): ImmutableSeq<Statement> {
    return stmts.map {
      val resolver = ExprResolver(global, local)
      
      when (it) {
        is Statement.Evaluate -> Statement.Evaluate(resolver.resolve(it.expr))
        is Statement.RawExpr -> Statement.RawExpr(resolver.resolve(it.expr))
        is Statement.Let -> {
          val value = resolver.resolve(it.value)
          val stmt = it.copy(value = value)
          
          local.getOrPut(it.name) {
            MutableSet.create()
          }.add(stmt.id)
          
          stmt
        }
      }
    }
  }
  
  fun resolve(fn: Function) {
    global.add(fn.name)
    
    val local: LocalResolveCtx = MutableMap.create()
    
    fn.parameters.forEach {
      local.getOrPut(it.name) {
        MutableSet.create()
      }.add(it.id)
    }
    
    fn.body = resolve(local, fn.body)
  }
}