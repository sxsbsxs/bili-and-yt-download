package com.sxsbsxs.biliandyt.engine.ytdlp

import com.chaquo.python.PyObject
import com.chaquo.python.Python

/** Builds real Python dict/list values for yt-dlp instead of Java Map proxies. */
object YtDlpPythonOptions {
    fun toPythonDict(python: Python, values: Map<String, Any>): PyObject {
        val result = python.getBuiltins().callAttr("dict")
        val view = result.asMap()
        values.forEach { (key, value) ->
            val pyValue = when (value) {
                is Map<*, *> -> {
                    val nested = value.entries.associate { (nestedKey, nestedValue) ->
                        nestedKey.toString() to (nestedValue ?: "")
                    }
                    toPythonDict(python, nested)
                }
                is List<*> -> PyObject.fromJava(value.toTypedArray())
                else -> PyObject.fromJava(value)
            }
            view[PyObject.fromJava(key)] = pyValue
        }
        return result
    }
}
