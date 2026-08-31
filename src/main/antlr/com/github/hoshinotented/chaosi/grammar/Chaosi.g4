grammar Chaosi;

@header {
package com.github.hoshinotented.chaosi.grammar;
}

fragment DIGIT : [0-9];
INT : DIGIT +;

KW_INT : 'int';
KW_BOOL : 'bool';
KW_STRING : 'string';
KW_ANY : 'any';
KW_PROD : '*';
KW_SUM : '+';
KW_COLON : ':';
KW_SEMICOLON : ';';
KW_COMMA : ',';
KW_DEF : 'def';
KW_LET : 'let';
KW_EQ : '=';
KW_LP : '(';
KW_RP : ')';

KW_IS : 'isCollapseTo';
KW_TRUE : 'true';
KW_FALSE : 'false';

WS : [ \n\r\t] -> skip;

fragment IDENT_START : [a-zA-Z_];
fragment IDENT_CONTINUE : [a-zA-Z_0-9];
IDENT : IDENT_START IDENT_CONTINUE*;

atomType : KW_INT | KW_BOOL | KW_STRING | KW_ANY | '(' type ')';
type
  : atomType
  | atomType KW_PROD type
  | atomType KW_SUM type;

args : expr? | expr (KW_COMMA expr)*;

atomExpr : INT
         | KW_TRUE
         | KW_FALSE
         | IDENT KW_LP args KW_RP
         | IDENT
         | '(' expr ')'
         ;
expr : IDENT KW_IS type
     | atomExpr
     ;

hasType : KW_COLON type;
param : IDENT hasType;

stmt : KW_LET IDENT hasType? KW_EQ expr
     | expr;

statement : stmt KW_SEMICOLON | expr;

fnBody : statement*;

fnDef : KW_DEF IDENT '(' (param? | param (',' param)*) ')' hasType? '{' fnBody '}';

program : fnDef*;