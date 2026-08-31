package com.github.hoshinotented.com.github.hoshinotented.chaosi.pretty

import com.github.hoshinotented.com.github.hoshinotented.chaosi.FunId
import com.github.hoshinotented.com.github.hoshinotented.chaosi.VarId
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIR
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRDetermineTree
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRFunction
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRParameter
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRValue
import kala.collection.mutable.MutableList
import org.aya.pretty.doc.Doc

object HIRPrettier {
  val KW_RETURN = Doc.plain("return")
  val KW_LET = Doc.plain("let")
  val KW_COLON = Doc.symbol(":")
  val KW_EQ = Doc.symbol("=")
  val KW_SEMICOLON = Doc.symbol(";")
  val KW_SEP = Doc.symbol("|")
  val KW_IS = Doc.plain("isCollapseTo")
  val KW_UNDETERM = Doc.plain("Choose")
  val KW_CASE = Doc.plain("case")
  val KW_IS_CASE = Doc.plain("is")
  val KW_DEF = Doc.plain("def")
  val LB = Doc.symbol("[")
  val RB = Doc.symbol("]")
  
  fun pretty(hir: HIR): Doc {
    return when (hir) {
      is HIR.Evaluate -> pretty(hir.value)
      is HIR.Let -> {
        val name = hir.name ?: Ident("_")
        Doc.sep(
          KW_LET,
          pretty(hir.id), Doc.plain(name.str),
          KW_COLON, pretty(hir.type),
          KW_EQ, pretty(hir.value),
        )
      }
      is HIR.Return -> Doc.sep(KW_RETURN, pretty(hir.value))
    }
  }
  
  fun pretty(v: HIRValue): Doc {
    return when (v) {
      is HIRValue.Bool -> Doc.plain(v.value.toString())
      is HIRValue.Integer -> Doc.plain(v.value.toString())
      is HIRValue.Str -> TODO()
      is HIRValue.Call -> {
        val name = Doc.plain(v.f.name.str)
        val args = v.args.map { pretty(it) }
        Doc.cat(name, Doc.parened(Doc.commaList(args)))
      }
      is HIRValue.CheckType -> Doc.sep(pretty(HIRValue.Var(v.varId)), KW_IS, pretty(v.ty))
      is HIRValue.Injection -> TODO()
      is HIRValue.Tuple -> TODO()
      is HIRValue.Undetermined -> {
        val possibility = v.possibilities.map { pretty(it) }
        val possibilityDoc = Doc.wrap(LB, RB, Doc.commaList(possibility))
        Doc.cat(KW_UNDETERM, possibilityDoc)
      }
      HIRValue.Unit -> TODO()
      is HIRValue.Var -> pretty(v.varId)
      is HIRValue.UndeterminedCall -> pretty(v.tree)
    }
  }
  
  fun pretty(case: HIRDetermineTree): Doc {
    return when (case) {
      is HIRDetermineTree.Done -> {
        val pos = case.fns.map {
          pretty(it.id)
        }
        
        val posDoc = Doc.wrap(LB, RB, Doc.commaList(pos))
        Doc.cat(KW_UNDETERM, posDoc)
      }
      is HIRDetermineTree.Determine -> {
        // case expr {
        //   is type0 -> {
        //     ..
        //   }
        //   is type1 -> {
        //     ..
        //   }
        // }
        
        val caseLine = Doc.sep(KW_CASE, pretty(case.value), Doc.symbol("{"))
        val casesDoc = MutableList.create<Doc>()
        
        for ((ty, case) in case.branches) {
          val isTypeLine = Doc.sep(KW_IS_CASE, pretty(ty), Doc.symbol("->"), Doc.symbol("{"))
          val caseBody = pretty(case)
          val wholeCaseDoc = Doc.vcat(isTypeLine, Doc.nest(2, caseBody), Doc.symbol("}"))
          casesDoc.append(wholeCaseDoc)
        }
        
        Doc.vcat(caseLine, Doc.nest(2, Doc.vcat(casesDoc)), Doc.symbol("}"))
      }
    }
  }
  
  fun pretty(ty: HIRType, wrap: Boolean = false): Doc {
    return when (ty) {
      HIRType.Bool -> Doc.plain("bool")
      HIRType.Empty -> Doc.plain("empty")
      HIRType.Integer -> Doc.plain("int")
      is HIRType.Product -> TODO()
      HIRType.String -> Doc.plain("string")
      is HIRType.Sum -> TODO()
      HIRType.Unit -> Doc.plain("()")
      is HIRType.Undetermined -> {
        val docs = ty.types.map { pretty(it, true) }
        val undeterm = Doc.join(Doc.spaced(KW_SEP), docs.toSeq())
        
        if (wrap) {
          Doc.parened(undeterm)
        } else {
          undeterm
        }
      }
      
      HIRType.Any -> Doc.plain("any")
    }
  }
  
  fun pretty(id: VarId): Doc {
    return Doc.plain("#${id.id}")
  }
  
  fun pretty(id: FunId): Doc {
    return Doc.plain("Fun#${id.id}")
  }
  
  fun pretty(p: HIRParameter): Doc {
    return Doc.sep(pretty(p.id), Doc.plain(p.name.str), KW_COLON, pretty(p.type))
  }
  
  fun pretty(f: HIRFunction): Doc {
    val types = f.parameters.map { pretty(it) }
    val defLine = Doc.sep(
      KW_DEF,
      pretty(f.ref.id),
      Doc.plain(f.ref.name.str),
      Doc.parened(Doc.commaList(types)),
      KW_COLON,
      pretty(f.returnType),
      Doc.symbol("{")
    )
    
    val endLine = Doc.symbol("}")
    val bodyLines = Doc.nest(2, Doc.vcat(f.body.map { pretty(it) }))
    
    return Doc.vcat(defLine, bodyLines, endLine)
  }
}