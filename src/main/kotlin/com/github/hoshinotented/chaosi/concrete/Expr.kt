package com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete

import com.github.hoshinotented.com.github.hoshinotented.chaosi.GlobalVar
import com.github.hoshinotented.com.github.hoshinotented.chaosi.VarId
import kala.collection.immutable.ImmutableSeq

@JvmInline
value class Ident(val str: String)

sealed interface Expr {
  data class Integer(val value: Int) : Expr
  data class Bool(val value: Boolean) : Expr
  data class Str(val value: String) : Expr
  
  data class Tuple(val values: ImmutableSeq<Expr>) : Expr
  data class App(val f: GlobalRef, val args: ImmutableSeq<Expr>) : Expr
  data class Ref(val ref: LocalRef) : Expr
  data class CheckType(val ref: LocalRef, val ty: ConcreteType) : Expr
}

sealed interface LocalRef {
  data class Raw(val ident: Ident) : LocalRef
  data class Resolved(val id: ImmutableSeq<VarId>) : LocalRef
}

sealed interface GlobalRef {
  data class Raw(val ident: Ident) : GlobalRef
  data class Resolved(val id: GlobalVar) : GlobalRef
}

sealed interface ConcreteType {
  object Integer : ConcreteType
  object Bool : ConcreteType
  object String : ConcreteType
  object Top : ConcreteType
  object Unit : ConcreteType
  
  data class Product(val types: ImmutableSeq<ConcreteType>) : ConcreteType
  data class Sum(val types: ImmutableSeq<ConcreteType>) : ConcreteType
}

sealed interface Statement {
  // let ...
  data class Let(val id: VarId, val name: Ident, val type: ConcreteType?, val value: Expr) : Statement
  
  // expr;
  data class Evaluate(val expr: Expr) : Statement
  
  // expr
  data class RawExpr(val expr: Expr) : Statement
}

data class Parameter(
  val id: VarId,
  val name: Ident,
  val type: ConcreteType,
)

data class Function(
  val ref: GlobalVar,
  val name: Ident,
  val parameters: ImmutableSeq<Parameter>,
  val returnType: ConcreteType,
  var body: ImmutableSeq<Statement>
)