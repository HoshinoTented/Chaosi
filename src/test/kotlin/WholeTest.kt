import com.github.hoshinotented.com.github.hoshinotented.chaosi.Normalizer
import com.github.hoshinotented.com.github.hoshinotented.chaosi.Prelude
import com.github.hoshinotented.com.github.hoshinotented.chaosi.check.ProgramResolver
import com.github.hoshinotented.com.github.hoshinotented.chaosi.check.StmtChecker
import com.github.hoshinotented.com.github.hoshinotented.chaosi.grammar.ChaosiProducer
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRFunction
import com.github.hoshinotented.com.github.hoshinotented.chaosi.pretty.HIRPrettier
import kala.collection.immutable.ImmutableSeq
import kotlin.random.asKotlinRandom
import kotlin.test.Test

class WholeTest {
  companion object {
    fun check(code: String): ImmutableSeq<HIRFunction> {
      val producer = ChaosiProducer()
      val funs = producer.parse(code)
      val prelude = Prelude(producer.varPool, producer.fnPool)
      val resolver = ProgramResolver(prelude.init())
      funs.forEach { resolver.resolve(it) }
      
      val checker = StmtChecker(prelude.globalCtx)
      val checked = funs.map { checker.check(it) }
      
      return checked
    }
    
    fun runMain(code: String) {
      val fns = check(code)
      
      fns.forEach {
        println(HIRPrettier.pretty(it).debugRender())
      }
      
      val main = fns.find { it.ref.name.str == "main" }.get()
      val seed = System.nanoTime()
      val rand = java.util.Random(seed)
      val normalizer = Normalizer(rand.asKotlinRandom())
      
      println("Using rand seed: $seed")
      normalizer.call(main, ImmutableSeq.empty())
    }
  }
  
  @Test
  fun test() {
    runMain("""
      def pick(): int {
        let a : int = 1;
        let a : int = 2;
        a
      }
      
      def main() {
        let a = pick();
        let a : bool = true;
        let b = a;
        
        print(b);
        let c = if(b isCollapseTo bool, 1, 2);
        print(c)
      }
    """.trimIndent())
  }
  
  @Test
  fun testTypeRestrict() {
    runMain("""
      def main() {
        let a = 5;
        let a = true;
        let b = add(a, 1);
        
        print(b)
      }
    """.trimIndent())
  }
  
  @Test
  fun testOverride() {
    runMain("""
      def foo(a : int) : int {
        a
      }
      
      def foo(a : bool) : bool {
        a
      }
      
      def main() {
        let a : int = 1;
        let a : bool = true;
        let b = foo(a);
        print(b)
      }
    """.trimIndent())
  }
  
  @Test
  fun testDependentOverride() {
    runMain("""
      def foo(a : int, b : int) : int {
        add(a, b)
      }
      
      def foo(a : bool, b : bool) : bool {
        a
      }
      
      def main() {
        let a : int = 1;
        let a : bool = true;
        let b = a;
        let c = foo(b, b);
        print(c)
      }
    """.trimIndent())
  }
}