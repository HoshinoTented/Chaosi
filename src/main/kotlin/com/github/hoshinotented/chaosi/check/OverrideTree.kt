package com.github.hoshinotented.com.github.hoshinotented.chaosi.check

import com.github.hoshinotented.com.github.hoshinotented.chaosi.GlobalVar
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRParameter
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType
import kala.collection.SeqView
import kala.collection.immutable.ImmutableMap
import kala.collection.immutable.ImmutableSeq
import kala.collection.mutable.MutableMap
import kala.collection.mutable.MutableSet

// Each [Done] node must have the same depth
sealed interface OverrideNode {
  data class Case(val branches: ImmutableMap<HIRType.Determined, OverrideNode>) : OverrideNode {
    init {
      assert(branches.isNotEmpty)
    }
  }
  
  data class Done(val possibilities: ImmutableSeq<GlobalVar>) : OverrideNode
  
  /**
   * Merge two [OverrideNode], two nodes must have the same depth
   */
  fun merge(other: OverrideNode): OverrideNode {
    return when (this) {
      is Case if other is Case -> {
        val map = MutableMap.from(branches)
        for ((k, v) in other.branches) {
          val exists = map.getOption(k)
          if (exists.isEmpty) {
            map[k] = v
          } else {
            map[k] = exists.get().merge(v)
          }
        }
        
        Case(map.toImmutableMap())
      }
      is Done if other is Done -> {
        Done(this.possibilities.appendedAll(other.possibilities))
      }
      else -> throw RuntimeException("unreachable")
    }
  }
}

private fun buildOverrideNode(params: SeqView<HIRParameter>, fn: GlobalVar): OverrideNode {
  if (params.isEmpty) {
    return OverrideNode.Done(ImmutableSeq.of(fn))
  }
  
  val param = params.first
  val remains = params.drop(1)
  
  // TODO: try to convert to tailrec
  val remainsNode = buildOverrideNode(remains, fn)
  
  return OverrideNode.Case(ImmutableMap.of(param.type, remainsNode))
}

class GlobalContext {
  private val map: MutableMap<Ident, OverrideNode> = MutableMap.create()
  
  fun add(params: ImmutableSeq<HIRParameter>, fn: GlobalVar) {
    // we still add empty parameter function, so that the user can use them ambiguously (like variable)
    
    val key = fn.name
    val node = buildOverrideNode(params.view(), fn)
    
    if (! map.containsKey(key)) {
      map[key] = node
    } else {
      val exist = map[key]
      val merged = exist.merge(node)
      map[key] = merged
    }
  }
  
  fun get(name: Ident): OverrideNode? {
    return map.getOrNull(name)
  }
  
  fun resolveContext(): MutableSet<Ident> {
    return MutableSet.from(map.keysView())
  }
}