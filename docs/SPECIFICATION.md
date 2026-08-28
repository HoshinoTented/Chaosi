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
  let c : bool = b      // 只有 b : bool 会被
}
```

## 内置函数

* `int` 相关的操作
* `print(o : any)`
* 类型转换操作: `asInt(o : any) : int`, `asBool(o : any) : bool` 等, 不含积类型与和类型 (懒得做)