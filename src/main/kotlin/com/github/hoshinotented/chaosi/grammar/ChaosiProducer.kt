package com.github.hoshinotented.com.github.hoshinotented.chaosi.grammar

import com.github.hoshinotented.chaosi.grammar.ChaosiLexer
import com.github.hoshinotented.chaosi.grammar.ChaosiParser
import com.github.hoshinotented.com.github.hoshinotented.chaosi.FunId
import com.github.hoshinotented.com.github.hoshinotented.chaosi.GlobalVar
import com.github.hoshinotented.com.github.hoshinotented.chaosi.IdPool
import com.github.hoshinotented.com.github.hoshinotented.chaosi.VarId
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.ConcreteType
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Expr
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Function
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Ident
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.LocalRef
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Parameter
import com.github.hoshinotented.com.github.hoshinotented.chaosi.concrete.Statement
import kala.collection.immutable.ImmutableSeq
import org.antlr.v4.runtime.CharStreams
import org.antlr.v4.runtime.CommonTokenStream
import org.antlr.v4.runtime.tree.TerminalNode

class ChaosiProducer {
  val varPool: IdPool = IdPool()
  val fnPool: IdPool = IdPool()
  
  fun nextVar(): VarId {
    return VarId(varPool.next())
  }
  
  fun nextFn(): FunId {
    return FunId(fnPool.next())
  }
  
  fun parse(code: String): ImmutableSeq<Function> {
    val lexer = ChaosiLexer(CharStreams.fromString(code))
    val tokens = CommonTokenStream(lexer)
    val parser = ChaosiParser(tokens)
    val ctx = parser.program()
    
    return program(ctx)
  }
  
  fun program(ctx: ChaosiParser.ProgramContext): ImmutableSeq<Function> {
    return ImmutableSeq.from(ctx.fnDef().map { fnDef(it) })
  }
  
  fun fnDef(ctx: ChaosiParser.FnDefContext): Function {
    val ident = ident(ctx.IDENT())
    val fnId = GlobalVar(ident, nextFn())
    val params = ImmutableSeq.from(ctx.param().map { param(it) })
    val ret = ctx.hasType()?.let { hasType(it) } ?: ConcreteType.Top
    val body = ImmutableSeq.from(ctx.fnBody().statement().map { statement(it) })
    
    return Function(fnId, ident, params, ret, body)
  }
  
  fun statement(ctx: ChaosiParser.StatementContext): Statement {
    val stmt = ctx.stmt()
    
    if (stmt != null) {
      return stmt(stmt)
    } else {
      val expr = ctx.expr()!!
      return Statement.RawExpr(expr(expr))
    }
  }
  
  fun stmt(ctx: ChaosiParser.StmtContext): Statement {
    if (ctx.KW_LET() != null) {
      val id = nextVar()
      val ident = ident(ctx.IDENT())
      val type = ctx.hasType()?.let {
        hasType(it)
      }
      
      val value = expr(ctx.expr())
      
      return Statement.Let(id, ident, type, value)
    }
    
    val expr = expr(ctx.expr()!!)
    
    return Statement.Evaluate(expr)
  }
  
  fun ident(node: TerminalNode): Ident {
    val ident = node.text
    return Ident(ident)
  }
  
  fun param(ctx: ChaosiParser.ParamContext): Parameter {
    val id = nextVar()
    val ident = ident(ctx.IDENT())
    val type = hasType(ctx.hasType())
    
    return Parameter(id, ident, type)
  }
  
  fun hasType(ctx: ChaosiParser.HasTypeContext): ConcreteType {
    return type(ctx.type())
  }
  
  fun type(ctx: ChaosiParser.TypeContext): ConcreteType {
    val left = atomType(ctx.atomType())
    val right = type(ctx.type() ?: return left)
    
    when {
      ctx.KW_PROD() != null -> {
        if (left is ConcreteType.Product) {
          return ConcreteType.Product(left.types.appended(right))
        } else {
          return ConcreteType.Product(ImmutableSeq.of(left, right))
        }
      }
      ctx.KW_SUM() != null -> {
        if (left is ConcreteType.Sum) {
          return ConcreteType.Sum(left.types.appended(right))
        } else {
          return ConcreteType.Sum(ImmutableSeq.of(left, right))
        }
      }
      else -> TODO("unreachable")
    }
  }
  
  fun atomType(ctx: ChaosiParser.AtomTypeContext): ConcreteType {
    if (ctx.KW_INT() != null) return ConcreteType.Integer
    if (ctx.KW_BOOL() != null) return ConcreteType.Bool
    if (ctx.KW_STRING() != null) return ConcreteType.String
    if (ctx.KW_ANY() != null) return ConcreteType.Top
    
    return type(ctx.type())
  }
  
  fun expr(ctx: ChaosiParser.ExprContext): Expr {
    return when {
      ctx.KW_IS() != null -> {
        val ty = type(ctx.type())
        val id = ident(ctx.IDENT())
        
        Expr.CheckType(LocalRef.Raw(id), ty)
      }
      else -> atomExpr(ctx.atomExpr())
    }
  }
  
  fun atomExpr(ctx: ChaosiParser.AtomExprContext): Expr {
    when {
      ctx.IDENT() != null -> {
        val ident = ident(ctx.IDENT())
        
        if (ctx.KW_LP() == null) {
          return Expr.Ref(LocalRef.Raw(ident))
        }
        
        // application
        val args = ImmutableSeq.from(ctx.args().expr().map { expr(it) })
        return Expr.App(ident, args)
      }
      ctx.INT() != null -> {
        return Expr.Integer(integer(ctx.INT()))
      }
      ctx.KW_TRUE() != null -> return Expr.Bool(true)
      ctx.KW_FALSE() != null -> return Expr.Bool(true)
      else -> {
        return expr(ctx.expr())
      }
    }
  }
  
  fun integer(node: TerminalNode): Int {
    return node.text.toInt()
  }
}