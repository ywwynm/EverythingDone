// sherpa-onnx v1.13.8, Apache-2.0. JNI API retained; verified runtime loaded separately.
package com.k2fsa.sherpa.onnx

data class QnnConfig(
    var backendLib: String = "",
    var contextBinary: String = "",
    var systemLib: String = "",
)
