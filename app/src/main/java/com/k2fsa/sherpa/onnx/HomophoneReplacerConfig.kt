// sherpa-onnx v1.13.8, Apache-2.0. JNI API retained; verified runtime loaded separately.
package com.k2fsa.sherpa.onnx

data class HomophoneReplacerConfig(
    var dictDir: String = "", // unused
    var lexicon: String = "",
    var ruleFsts: String = "",
)
