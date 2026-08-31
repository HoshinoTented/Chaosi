package com.github.hoshinotented.com.github.hoshinotented.chaosi.check

import com.github.hoshinotented.com.github.hoshinotented.chaosi.VarId
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.ConcreteType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Expr
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.LocalRef
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRDetermineTree
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRValue
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.asPossibilities
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.isPrimitiveType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.isTypeDetermined
import kala.collection.SeqView
import kala.collection.immutable.ImmutableMap
import kala.collection.immutable.ImmutableSeq
import kala.collection.immutable.ImmutableSet
import kala.collection.mutable.MutableList
import kala.collection.mutable.MutableMap
import kala.collection.mutable.MutableSet

data class Judgement(val value: HIRValue, val type: HIRType)

class TypeChecker(val global: GlobalContext, val context: LocalContext) {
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
      is Expr.App -> checkOverride(expr.f, expr.args, type).value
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
      is Expr.App -> checkOverride(expr.f, expr.args, null)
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
  
  data class CheckedOverride(
    val tree: HIRDetermineTree,
    val types: ImmutableSet<HIRType.Determined>,
  )
  
  private fun updateLocal(id: VarId, type: HIRType.Determined): TypeChecker {
    val newCtx = LocalContext(MutableMap.from(context.context))
    newCtx.update(id, type)
    
    return TypeChecker(global, newCtx)
  }
  
  fun checkOverride(f: Ident, args: ImmutableSeq<Expr>, ret: HIRType.Determined?): Judgement {
    val tree = global.get(f)!!    // already resolved
    val result = doCheckOverride(tree, args.view(), ret)
    return refineCheckedOverride(result)
  }
  
  /**
   * 将 [CheckedOverride] 转化为 [Judgement], 如果这个 [CheckedOverride] 中的
   * [HIRDetermineTree] 是一条链, 并且其最终可能性只有 1 个函数, 那么转化为 [HIRValue.Call], 否则转化为 [HIRValue.UndeterminedCall]
   */
  fun refineCheckedOverride(co: CheckedOverride): Judgement {
    val value = refineDetermineTree(co.tree)
      ?: HIRValue.UndeterminedCall(co.tree)
    
    return Judgement(value, HIRType.Undetermined.of(co.types))
  }
  
  fun refineDetermineTree(tree: HIRDetermineTree): HIRValue.Call? {
    var tree = tree
    val args = MutableList.create<HIRValue>()
    
    while (true) {
      when (tree) {
        is HIRDetermineTree.Determine -> {
          if (tree.branches.sizeEquals(1)) {
            args.append(tree.value)
            tree = tree.branches.valuesView().any
          } else {
            return null
          }
        }
        is HIRDetermineTree.Done -> break
      }
    }
    
    if (tree.fns.sizeEquals(1)) {
      val f = tree.fns.any
      return HIRValue.Call(f, args.toSeq())
    } else {
      return null
    }
  }
  
  /**
   * 根据 [tree] 的 case:
   * * 如果只有一个 case, 那么这个参数的类型是确定的, 直接进行 `check(args : T)`
   * * 如果有多个 case, 那么类型参数不是确定的, 先进行 synth 在判断 case 是否满足参数.
   *
   * 该函数会更新 [LocalContext], 调用前需要对 LocalContext 进行复制并使用一个新的 TypeChecker.
   *
   * @param tree case tree, 其深度必须与 [args] 相等
   */
  fun doCheckOverride(tree: OverrideNode, args: SeqView<Expr>, ret: HIRType.Determined?): CheckedOverride {
    when (tree) {
      is OverrideNode.Done -> {
        assert(args.isEmpty)
        
        val vars = if (ret != null) {
          tree.possibilities.filter {
            val actualType = it.returnType
            TypeCompare.compare(actualType, ret)
          }
        } else {
          tree.possibilities
        }
        
        val ty = vars.map { it.returnType }
        
        return CheckedOverride(HIRDetermineTree.Done(vars), ty.toSet())
      }
      is OverrideNode.Case -> {
        val branches = tree.branches
        val arg = args.first
        val remains = args.drop(1)
        
        // if branches has only one case, then do inherit instead of synthesize
        if (branches.sizeEquals(1)) {
          val ty = branches.keysView().any
          val branch = branches.valuesView().any
          val checkedArg = inherit(arg, ty)
          
          val restTree = doCheckOverride(branch, remains, ret)
          val cases = ImmutableMap.of(ty, restTree.tree)
          val tree = HIRDetermineTree.Determine(cases, checkedArg)
          
          return CheckedOverride(tree, restTree.types)
        } else {
          val checkedArg = synthesize(arg)
          val cases = MutableMap.create<HIRType.Determined, HIRDetermineTree>()
          val types = MutableSet.create<HIRType.Determined>()
          
          // TODO: always add `any` case, you need to solve the case that `checkedArg` is also `any`
          for (case in checkedArg.type.asPossibilities()) {
            val tree = branches.getOrNull(case)
              // type mismatch: the argument has too many possibilities
              ?: throw RuntimeException("Too many possibilities")
            
            val checker = if (checkedArg.value is HIRValue.Var) {
              updateLocal(checkedArg.value.varId, case)
            } else {
              this
            }
            
            // check remaining arguments with new checker
            val jdg = checker.doCheckOverride(tree, remains, ret)
            types.addAll(jdg.types)
            cases[case] = jdg.tree
          }
          
          val tree = HIRDetermineTree.Determine(cases.toImmutableMap(), checkedArg.value)
          return CheckedOverride(tree, types.toSet())
        }
      }
    }
  }
}