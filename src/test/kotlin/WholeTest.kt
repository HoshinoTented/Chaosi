import com.github.hoshinotented.com.github.hoshinotented.chaosi.Normalizer
import com.github.hoshinotented.com.github.hoshinotented.chaosi.Prelude
import com.github.hoshinotented.com.github.hoshinotented.chaosi.check.ProgramResolver
import com.github.hoshinotented.com.github.hoshinotented.chaosi.check.StmtChecker
import com.github.hoshinotented.com.github.hoshinotented.chaosi.grammar.ChaosiProducer
import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRFunction
import com.github.hoshinotented.com.github.hoshinotented.chaosi.pretty.HIRPrettier
import kala.collection.immutable.ImmutableSeq
import kotlin.test.Test

class WholeTest {
  companion object {
    fun check(code: String): ImmutableSeq<HIRFunction> {
      val producer = ChaosiProducer()
      val funs = producer.parse(code)
      val prelude = Prelude(producer.varPool)
      val resolver = ProgramResolver(prelude.init())
      funs.forEach { resolver.resolve(it) }
      
      val checked = funs.map { StmtChecker.check(it) }
      
      return checked
    }
  }
  
  @Test
  fun test() {
    val fns = check("""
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
    
    val main = fns.find { it.ref.name.str == "main" }.get()
    
    fns.forEach {
      println(HIRPrettier.pretty(it).debugRender())
    }
    
    Normalizer.call(main, ImmutableSeq.empty())
  }
}