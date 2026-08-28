package com.github.hoshinotented.com.github.hoshinotented.chaosi.check

import com.github.hoshinotented.com.github.hoshinotented.chaosi.GlobalVar
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Function
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Statement
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIR
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRFunction
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRParameter
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType
import kala.collection.mutable.MutableMap

object StmtChecker {
  fun check(fn: Function): HIRFunction {
    val params = fn.parameters.map {
      HIRParameter(
        it.id,
        it.name,
        TypeChecker.type(it.type),
      )
    }
    
    val ret = TypeChecker.type(fn.returnType)
    
    val context = LocalContext(MutableMap.create())
    
    for (param in params) {
      context.put(param.id, param.type)
    }
    
    // check statement
    
    val checker = TypeChecker(context)
    
    val body = fn.body.mapIndexed { i, stmt ->
      val isLast = fn.body.size() == i + 1
      
      val expected = if (isLast) ret else HIRType.Unit
      checkStatement(checker, stmt, expected)
    }
    
    return HIRFunction(
      fn.ref,
      params,
      ret,
      body
    )
  }
  
  fun checkStatement(tycker: TypeChecker, stmt: Statement, expected: HIRType.Determined): HIR {
    return when (stmt) {
      is Statement.Let -> {
        val ty = stmt.type?.let { TypeChecker.type(it) }
        val jdg = if (ty != null) {
          val value = tycker.inherit(stmt.value, ty)
          Judgement(value, ty)
        } else {
          tycker.synthesize(stmt.value)
        }
        
        tycker.context.put(stmt.id, jdg.type)
        HIR.Let(stmt.id, stmt.name, jdg.type, jdg.value)
      }
      is Statement.Evaluate -> {
        val jdg = tycker.synthesize(stmt.expr)
        
        if (expected != HIRType.Unit) {
          throw RuntimeException("Type mismatch")
        }
        
        HIR.Evaluate(jdg.value)
      }
      is Statement.RawExpr -> {
        HIR.Return(tycker.inherit(stmt.expr, expected))
      }
    }
  }
}