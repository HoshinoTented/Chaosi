# Chaosi Lang

Chaosi 语言是一款实验性语言, 其目的是实现不确定的语义.

## 基本语法设计

语法不是本语言的核心, 因此仅采用最基本的语法

* 类型: `int`(32 bit), `bool`, `string`, 积类型(包括空元组), 和类型, 不确定类型(用户无法使用, 仅类型推导可用), `any`(顶类型)
* 命令式:
  ```plain
  def foo(a: int, b: bool) : string {
    let c = add(a, 1);
    if b {
      "114"
    } else {
      to_string(c)
    }
  }
  ```
  
## 语义设计

语义的核心是保留不确定性, 也就是在歧义时保留所有可能的选项, 并在执行过程中逐步削减不确定性.
不确定性的来源:
* 重名的变量: 使用重名的变量会随机选择一个变量.
* 重载的函数: 使用不确定的重载会随机选择一个重载函数.
* 确定的重载 + 不确定的参数: ...
 
确定性的来源: 类型检查
* 类型的约束会剔除不确定性

## 例子

```plain
def foo(a: int) : int {
  a
}

def main() {
  let b : int = 1;
  let b : bool = true;
  
  print(foo(b))
}
```

这其中, `b` 会被创建为一个可能性为 `b : int` 和 `b : bool` 的 thunk,
在求值时, 由于需要的类型是 `int`, 因此只会选择 `b : int`.

这个机制在处理重载时更为麻烦, 因为每个不确定的组合都需要尝试, 我们可能会对重载函数建立 case tree.

特别的, `any` 类型会导致 thunk 选择随机选择可能性.
每个新的 `b` 都会创建新的 thunk, 因此:

```plain
def foo(a: int, b: bool) : int {
  a
}

def main() {
  let b : int = 1;
  let b : bool = true;
  
  print(foo(b, b))
}
```

`foo(b, b)` 中的两个 `b` 的类型不同.

如果使用 `let c = b;` 来尝试推导出 `b` 的类型, 那么它会是 `int | bool`. 这里 `|` 是不确定类型.

> 如果两个 `b` 的定义都是 `int` 的话, `let c = b` 下 `c` 的类型是 `int` 而不是 `int | int`,
> 这是为了与 `let c : int = b` 同步, 这种情况下左侧的 `c` 是 `int` 类型但是 `b` 可以有多种可能性.
> 也可以把 `int | int` 解释为一个不纯的 `int`, 这样就对应到普通编程语言里面了.

## 不确定性的类型检查

由于用户无法直接写出不确定类型, 目前唯一的期待不确定类型的方式是函数重载:
```plain
def foo(a : int) {}
def foo(a : bool) {}
```

此处对 `foo` 的调用期待的类型是 `int | bool`, 不过多参数下的情况更加复杂:

```plain
def foo(a : int, b : int) {}
def foo(a : bool, b : int) {}
def foo(a : string, b : string) {}
```

此处在某些情况下无法对 `foo` 进行调用, 假设有 `a : int | bool | string`,
那么 `b` 需要在 `a` 确定为 `int | bool` 是 `int`,
而确定为 `string` 是 `string`, 这在我们的类型系统中是无法做到的。

但仍然可以通过限制参数的可能性来调用 `foo`, 假设有 `a : int | bool` 那么只需要 `b : int` 就足够了.

可能会支持这种调用:
```plain
def foo(a : int, b : int) {}
def foo(a : bool, b : bool) {}
def main() {
  let a : int = 1
  let a : bool = true
  let b = a
  foo(b, b)
}
```

这里我们可以确定 `b` 的真实类型总是一致的(它是个确定的不确定类型), 所以 `foo(b, b)` 的调用是成立的.
可以考虑解糖成 instanceOf 判断, 或者至少实现上要等价:

```plain
def main() {
  let a : int = 1
  let a : bool = true
  let b = a
  
  if (b isCollapseTo int) {
    let b0 = int(b)
    foo(b0, b0)
  } else {
    if (b isCollaseTo bool) {
      let b0 = bool(b)
      foo(b0, b0)
    } else {
      unreachable
    }
  }
}
```

这种实现会不可避免地对同一个表达式进行多次类型检查.

## 不确定性的嵌套

不确定类型的嵌套会被拍扁, 但是在积类型或者和类型内的不确定性不受影响, 例如:

```plain
def use(a : int) {}

def main() {
  let a : int = 1
  let a : bool = false
  let c /* int | bool */ = a
  let c : string = ""
  let d /* int | bool | string */ = c
}
```

不过, 类型限制在嵌套的不确定类型上有特殊行为: 如果不确定类型有多种可能性, 且有期待的类型, 那么这个不确定的可能性将会被剔除.

```plain
def main() {
  let a : int = 1
  let a : bool = true
  let b /* int | bool */ = a
  let b : bool = false
  let c : bool = b      // 只会选择 b : bool, 因为 `b : int | bool` 不一定是 `bool`
}
```

## 内置函数

* `int` 相关的操作
* `print(o : any)`
* 类型转换操作: `asInt(o : any) : int`, `asBool(o : any) : bool` 等, 不含积类型与和类型 (懒得做)

## 关于重载解析的具体做法及其求值

首先对于每组重载, 构建 case tree.
在应用时, 根据给定参数的类型选择具体的 case, 要注意的是, 重载可能包含 `any` 类型的参数, 因此这个 case 总是被选择的.
然后对长度归纳应该就可以.
如果没有对应的 case 说明该参数不满足某条世界线的重载(如上文提到的).

类型检查应该将重载函数调用也变成一个 case tree, 根据参数的实际类型获取可能的调用方式再随机抽取.
不可以复用函数重载的 case tree, 因为它会被后续的函数定义修改.

有两种实现方式:
* 无依赖的 case tree: 类型检查将一个不确定的 call 变成一个 case tree (应该是对应重载组的 case tree 的一个子集)
  和一组检查过的表达式. 运行时根据表达式的具体类型通过 case tree 检索可能的调用. 类型检查会考虑对应位置的所有可能类型, 不依赖先前参数的具体类型.
* 有依赖的 case tree: 类型检查将一个不确定的 call 变成一个 case tree, 该 case tree 的节点还附带一个检查过的表达式.
  该表达式是基于先前的 case 都成立这个条件下被检查的, 因此可以支持在 `foo(int, int)` `foo(bool, bool)` `a : int | bool` 下进行 `f(a, a)` 的调用.
  或者支持在 `foo(int, any)` `foo(bool, bool)` `a : int | bool` `b : int` `b : bool` 下进行 `foo(a, b)` 的调用, 这次调用会根据 `a` 的具体类型来决定 `b` 的可能性,
  比如在 `a : int` 时选择 `b : int` 和 `b : bool`, 但在 `a : bool` 时只选择 `b : bool`.