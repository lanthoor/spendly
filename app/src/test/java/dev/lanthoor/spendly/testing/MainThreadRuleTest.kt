package dev.lanthoor.spendly.testing

import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.junit.runner.Description
import org.junit.runners.model.Statement

class MainThreadRuleTest {
    private fun startATest() = MainThreadRule().apply(
        object : Statement() {
            override fun evaluate() = Unit
        },
        Description.EMPTY
    ).evaluate()

    @Test
    fun `work left on another thread can come back while the next test starts`() {
        startATest()
        val isDone = AtomicBoolean()
        val leftover = thread {
            while (!isDone.get()) Dispatchers.Main.isDispatchNeeded(EmptyCoroutineContext)
        }
        try {
            repeat(STARTS) { startATest() }
        } finally {
            isDone.set(true)
            leftover.join()
        }
    }

    private companion object {
        const val STARTS = 20_000
    }
}
