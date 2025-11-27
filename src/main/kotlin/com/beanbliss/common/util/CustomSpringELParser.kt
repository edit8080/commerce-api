package com.beanbliss.common.util

import org.springframework.expression.ExpressionParser
import org.springframework.expression.spel.standard.SpelExpressionParser
import org.springframework.expression.spel.support.StandardEvaluationContext

/**
 * SpEL(Spring Expression Language) 파서
 */
object CustomSpringELParser {
    private val parser: ExpressionParser = SpelExpressionParser()

    fun getDynamicValue(
        parameterNames: Array<String>,
        args: Array<Any?>,
        key: String
    ): String? {
        val context = StandardEvaluationContext()

        parameterNames.forEachIndexed { index, name ->
            context.setVariable(name, args[index])
        }

        return parser.parseExpression(key).getValue(context, String::class.java)
    }
}
