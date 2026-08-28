package com.github.hoshinotented.com.github.hoshinotented.chaosi.check

import com.github.hoshinotented.com.github.hoshinotented.chaosi.VarId
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.ConcreteType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Expr
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.GlobalRef
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.LocalRef
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRValue
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.isPrimitiveType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.isTypeDetermined
import kala.collection.immutable.ImmutableSeq
import kala.collection.mutable.MutableList

data class Judgement(val value: HIRValue, val type: HIRType)

class TypeChecker(val context: LocalContext) {
  companion object {
    fun type(ty: ConcreteType): HIRType.Determined {
      return when (ty) {
        is ConcreteType.Product -> HIRType.Product(ty.types.map { type(it) })
        is ConcreteType.Sum -> HIRType.Sum(ty.types.map { type(it) })
        
        ConcreteType.Integer -> HIRType.Integer
        ConcreteType.Bool -> HIRType.Bool
        ConcreteType.String -> HIRType.String
        ConcreteType.Unit -> HIRType.Unit
        ConcreteType.Top -> HIRType.Any
      }
    }
  }
  
  fun inherit(expr: Expr, type: HIRType.Determined): HIRValue {
    return when (expr) {
//      is Expr.App -> {}
      is Expr.Ref -> checkRef(expr, type).value
      else -> {
        val jdg = synthesize(expr)
        if (! TypeCompare.compare(jdg.type, type)) {
          throw RuntimeException("Type mismatch: ${jdg.type} against to $type")
        }
        
        jdg.value
      }
    }
  }
  
  fun synthesize(expr: Expr): Judgement {
    return when (expr) {
      is Expr.App -> {
        if (expr.f !is GlobalRef.Resolved) {
          throw RuntimeException("unresolved")
        }
        
        // TODO: do override resolve here, for now we only implement local override resolve
        val head = expr.f.id
        
        val params = head.core.parameters
        if (expr.args.size() != params.size()) {
          throw Exception("Function argument size mismatch")
        }
        
        val checked = expr.args.view()
          .zip(params)
          .map { (e, t) -> inherit(e, t.type) }
          .toSeq()
        
        val value = HIRValue.Call(head, checked)
        
        Judgement(value, head.core.returnType)
      }
      is Expr.Ref -> checkRef(expr, null)
      is Expr.Tuple -> {
        val jdgs = expr.values.map {
          synthesize(it)
        }
        
        val tuple = jdgs.map { it.value }
        val types = jdgs.map { it.type }
        
        Judgement(
          HIRValue.Tuple(tuple),
          HIRType.Product(types)
        )
      }
      is Expr.CheckType -> {
        if (expr.ref !is LocalRef.Resolved) {
          throw RuntimeException("unresolved")
        }
        
        if (expr.ref.id.size() != 1) {
          throw RuntimeException("Cannot check type on ambiguous type")
        }
        
        val checkIf = type(expr.ty)
        val id = expr.ref.id.first
        val ty = context[id]
        
        if (isTypeDetermined(ty)) {
            throw RuntimeException("Checking type on determined type is meaningless")
        } else {
          // TODO: then we can't check if a variable is a product
          if (! isPrimitiveType(checkIf)) {
            throw RuntimeException("Checking type against to non-primitive type is unsupported")
          }
          
          val possible = ty.types.contains(checkIf)
          if (! possible) {
            throw RuntimeException("This check type is never success")
          }
        }
        
        val value = HIRValue.CheckType(id, checkIf)
        Judgement(value, HIRType.Bool)
      }
      is Expr.Bool -> Judgement(HIRValue.Bool(expr.value), HIRType.Bool)
      is Expr.Integer -> Judgement(HIRValue.Integer(expr.value), HIRType.Integer)
      is Expr.Str -> Judgement(HIRValue.Str(expr.value), HIRType.String)
    }
  }
  
  /**
   * 根据类型 [expected] 检查对变量的引用 [expr].
   * 这个函数应当:
   * * 在没有 [expected] 的时候从上下文收集所有被引用到的变量
   * * 在有 [expected] 的时候从上下文收集所有符合 [expected] 的, 被引用到的变量. 不确定的变量会被剔除, 即使它有可能坍缩到 [expected].
   */
  fun checkRef(expr: Expr.Ref, expected: HIRType.Determined?): Judgement {
    if (expr.ref !is LocalRef.Resolved) {
      throw RuntimeException("unresolved")
    }
    
    val ids: ImmutableSeq<VarId>
    val types: ImmutableSeq<HIRType>
    
    if (expected == null || expected === HIRType.Any) {
      ids = expr.ref.id
      types = ids.map { context[it] }
    } else {
      val possibleIds = MutableList.create<VarId>()
      types = ImmutableSeq.of(expected)
      
      for (id in expr.ref.id) {
        val ty = context[id]
        if (isTypeDetermined(ty) && ty == expected) {
          possibleIds.append(id)
        }
        
        // for non-determined variable, we can't check it during runtime, so we just drop it
      }
      
      ids = ImmutableSeq.from(possibleIds)
    }
    
    if (ids.isEmpty) {
      throw RuntimeException("No available possibility")
    }
    
    val type = HIRType.Undetermined.of(types)
    val value = if (ids.size() == 1) {
      HIRValue.Var(ids.first)
    } else {
      HIRValue.Undetermined(ids)
    }
    
    return Judgement(value, type)
  }
}