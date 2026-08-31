package com.github.hoshinotented.com.github.hoshinotented.chaosi

import com.github.hoshinotented.com.github.hoshinotented.chaosi.check.TypeCompare
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIR
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRBuiltin
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRDetermineTree
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRFunction
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRGlobal
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRValue
import kala.collection.immutable.ImmutableSeq
import kala.collection.mutable.MutableList
import kala.collection.mutable.MutableMap
import kotlin.random.Random

class Normalizer(val rand: Random = Random.Default) {
  /**
   * @param env value of each variable, must in normal form
   */
  fun normalize(stmts: ImmutableSeq<HIR>, env: MutableMap<VarId, HIRValue>): HIRValue {
    for (stmt in stmts) {
      when (stmt) {
        is HIR.Let -> {
          val value = normalize(stmt.value, env)
          env[stmt.id] = value
        }
        is HIR.Evaluate -> {
          normalize(stmt.value, env)
        }
        is HIR.Return -> {
          return normalize(stmt.value, env)
        }
      }
    }
    
    throw RuntimeException("Unreachable")
  }
  
  fun normalize(v: HIRValue, env: MutableMap<VarId, HIRValue>): HIRValue {
    return when (v) {
      is HIRValue.Call -> {
        call(v.f.core, v.args.map { normalize(it, env) })
      }
      is HIRValue.UndeterminedCall -> call(v.tree, MutableList.create(), env)
      is HIRValue.CheckType -> {
        val value = env[v.varId]
        val ty = synth(value)
        val result = TypeCompare.compare(ty, v.ty)
        
        HIRValue.Bool(result)
      }
      is HIRValue.Injection -> TODO()
      is HIRValue.Tuple -> {
        HIRValue.Tuple(v.values.map { normalize(it, env) })
      }
      is HIRValue.Undetermined -> {
        val rand = rand.nextInt(v.possibilities.size())
        val id = v.possibilities[rand]
        env[id]
      }
      is HIRValue.Var -> env[v.varId]
      // normal form
      is HIRValue.Bool, is HIRValue.Integer, is HIRValue.Str, HIRValue.Unit -> v
    }
  }
  
  fun call(tree: HIRDetermineTree, args: MutableList<HIRValue>, env: MutableMap<VarId, HIRValue>): HIRValue {
    var tree = tree
    
    while (true) {
      when (tree) {
        is HIRDetermineTree.Determine -> {
          val v = normalize(tree.value, env)
          args.append(v)
          
          if (tree.branches.sizeEquals(1)) {
            // do not synth
            tree = tree.branches.valuesView().any
          } else {
            val ty = synth(v)
            val case = tree.branches[ty]
            tree = case
          }
        }
        is HIRDetermineTree.Done -> {
          val rand = rand.nextInt(tree.fns.size())
          val id = tree.fns[rand]
          return call(id.core, args.toSeq())
        }
      }
    }
  }
  
  /**
   * All arguments must in normal form, i.e. no variable
   */
  fun call(g : HIRGlobal, args: ImmutableSeq<HIRValue>): HIRValue {
    return when (g) {
      is HIRBuiltin -> g.call(args)
      is HIRFunction -> {
        if (! g.parameters.sizeEquals(args)) {
          throw RuntimeException("Function arguments mismatch")
        }
        
        val env = MutableMap.create<VarId, HIRValue>()
        
        g.parameters.forEachWith(args) { p, a ->
          env[p.id] = a
        }
        
        normalize(g.body, env)
      }
    }
  }
}

private fun synth(v: HIRValue): HIRType.Determined {
  return when (v) {
    is HIRValue.Bool -> HIRType.Bool
    is HIRValue.Integer -> HIRType.Integer
    is HIRValue.Str -> HIRType.String
    HIRValue.Unit -> HIRType.Unit
    is HIRValue.Injection, is HIRValue.Tuple -> TODO()
    else -> throw RuntimeException("unreachable")
  }
}