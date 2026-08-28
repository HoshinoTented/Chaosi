package com.github.hoshinotented.com.github.hoshinotented.chaosi.check

import com.github.hoshinotented.com.github.hoshinotented.chaosi.hir.HIRType

object TypeCompare {
  fun compare(actual: HIRType, expected: HIRType): Boolean {
    // user can not write Undetermined type directly
    assert(expected !is HIRType.Undetermined)
    
    return expected is HIRType.Any || actual == expected
  }
}