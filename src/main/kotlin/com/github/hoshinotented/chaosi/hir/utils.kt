package com.github.hoshinotented.com.github.hoshinotented.chaosi.hir

import kala.collection.immutable.ImmutableSeq
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract

@OptIn(ExperimentalContracts::class)
fun isTypeDetermined(type: HIRType): Boolean {
  contract {
    returns(false) implies (type is HIRType.Undetermined)
    returns(true) implies (type is HIRType.Determined)
  }
  
  return when (type) {
    is HIRType.Determined -> true
    is HIRType.Undetermined -> false
  }
}

fun isPrimitiveType(type: HIRType): Boolean {
  return when (type) {
    HIRType.Bool, HIRType.Empty, HIRType.Integer, HIRType.Unit, HIRType.String -> true
    else -> false
  }
}

fun HIRType.asPossibilities(): ImmutableSeq<HIRType.Determined> {
  return when (this) {
    is HIRType.Determined -> ImmutableSeq.of(this)
    is HIRType.Undetermined -> this.types.toSeq()
  }
}