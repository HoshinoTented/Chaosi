package com.github.hoshinotented.com.github.hoshinotented.chaosi.hir

import com.github.hoshinotented.com.github.hoshinotented.chaosi.FunId
import com.github.hoshinotented.com.github.hoshinotented.chaosi.GlobalVar
import com.github.hoshinotented.com.github.hoshinotented.chaosi.VarId
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.pretty.HIRPrettier
import kala.collection.immutable.ImmutableMap
import kala.collection.immutable.ImmutableSeq
import kala.collection.immutable.ImmutableSet
import org.aya.pretty.doc.Doc
import org.aya.pretty.doc.Docile

sealed interface HIR : Docile {
  override fun toDoc(): Doc {
    return HIRPrettier.pretty(this)
  }
  
  data class Let(val id: VarId, val name: Ident?, val type: HIRType, val value: HIRValue) : HIR
  data class Evaluate(val value: HIRValue) : HIR
  data class Return(val value: HIRValue) : HIR
}

sealed interface HIRValue : Docile {
  override fun toDoc(): Doc {
    return HIRPrettier.pretty(this)
  }
  
  data class Integer(val value: Int) : HIRValue
  data class Bool(val value: Boolean) : HIRValue
  data class Str(val value: String) : HIRValue
  
  object Unit : HIRValue
  
  data class Tuple(val values: ImmutableSeq<HIRValue>) : HIRValue {
    init {
      assert(values.size() > 1)
    }
  }
  
  data class Injection(val inject: HIRValue, val index: Int) : HIRValue
  
  data class Var(val varId: VarId) : HIRValue
  data class Call(val f: GlobalVar, val args: ImmutableSeq<HIRValue>) : HIRValue
  data class CheckType(val varId: VarId, val ty: HIRType.Determined) : HIRValue
  
  data class Undetermined(val possibilities: ImmutableSeq<VarId>) : HIRValue {
    init {
      assert(possibilities.size() > 1)
    }
  }
  
  data class UndeterminedCall(val tree: HIRDetermineTree) : HIRValue
}

sealed interface HIRType : Docile {
  override fun toDoc(): Doc {
    return HIRPrettier.pretty(this)
  }
  
  sealed interface Determined : HIRType
  
  object Integer : Determined
  object Bool : Determined
  object String : Determined
  
  object Any : Determined
  object Unit : Determined
  object Empty : Determined
  
  // TODO: what if we have a `(int | bool) * string`, still determined?
  data class Product(val types: ImmutableSeq<HIRType>) : Determined {
    init {
      assert(types.size() > 1)
    }
  }
  
  data class Sum(val types: ImmutableSeq<HIRType>) : Determined {
    init {
      assert(types.size() > 1)
    }
  }
  
  data class Undetermined(val types: ImmutableSet<Determined>) : HIRType {
    companion object {
      fun of(types: ImmutableSeq<HIRType>): HIRType {
        if (types.size() == 1) {
          return types.first
        }
        
        val set = mutableSetOf<Determined>()
        
        types.forEach {
          when (it) {
            is Determined -> {
              set.add(it)
            }
            is Undetermined -> {
              set.addAll(it.types)
            }
          }
        }
        
        if (set.size == 1) {
          return set.first()
        }
        
        return Undetermined(ImmutableSet.from(set))
      }
      
      fun of(types: ImmutableSet<Determined>): HIRType {
        assert(types.isNotEmpty)
        
        if (types.sizeEquals(1)) {
          return types.any
        }
        
        return Undetermined(types)
      }
    }
    
    
    init {
      assert(types.size() > 1)
    }
  }
}

sealed interface HIRDetermineTree {
  data class Done(val fns: ImmutableSeq<GlobalVar>) : HIRDetermineTree
  
  data class Determine(val branches: ImmutableMap<HIRType.Determined, HIRDetermineTree>, val value: HIRValue) : HIRDetermineTree {
    init {
      // when branches.size() == 1, that means `value` has type `branches.keys().first`
      assert(branches.size() >= 1)
    }
  }
}

data class HIRParameter(
  val id: VarId,
  val name: Ident,
  val type: HIRType.Determined,
)

sealed interface HIRGlobal {
  val ref: GlobalVar
  val parameters: ImmutableSeq<HIRParameter>
  val returnType: HIRType.Determined
}

data class HIRFunction(
  override val ref: GlobalVar,
  override val parameters: ImmutableSeq<HIRParameter>,
  override val returnType: HIRType.Determined,
  val body: ImmutableSeq<HIR>,
) : HIRGlobal {
  init {
    ref.core = this
  }
  
  val name: Ident get() = ref.name
}

abstract class HIRBuiltin(name: String, id: FunId, ret: HIRType.Determined) : HIRGlobal {
  override val returnType: HIRType.Determined = ret
  override val ref: GlobalVar = GlobalVar(Ident(name), id).also {
    it.core = this
    it.returnType = ret
  }
  
  abstract fun call(args: ImmutableSeq<HIRValue>): HIRValue
}