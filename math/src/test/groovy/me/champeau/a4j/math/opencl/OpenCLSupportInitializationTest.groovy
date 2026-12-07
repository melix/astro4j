/*
 * Copyright 2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package me.champeau.a4j.math.opencl

import spock.lang.Specification
import spock.util.concurrent.PollingConditions

import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class OpenCLSupportInitializationTest extends Specification {
    private static final int THREADS = 16

    private String previousProperty
    private OpenCLContext previousContext

    def setup() {
        previousProperty = System.getProperty(OpenCLSupport.OPENCL_SYSTEM_PROPERTY)
        previousContext = OpenCLSupport.SHARED_CONTEXT.getAndSet(null)
        OpenCLSupport.AVAILABILITY_PROBE.set(null)
    }

    def cleanup() {
        def created = OpenCLSupport.SHARED_CONTEXT.getAndSet(previousContext)
        if (created != null && !created.is(previousContext)) {
            created.close()
        }
        if (previousProperty == null) {
            System.clearProperty(OpenCLSupport.OPENCL_SYSTEM_PROPERTY)
        } else {
            System.setProperty(OpenCLSupport.OPENCL_SYSTEM_PROPERTY, previousProperty)
        }
        OpenCLSupport.AVAILABILITY_PROBE.set(null)
    }

    def "the background initialization probes OpenCL and creates the context without being asked for it"() {
        given:
        System.setProperty(OpenCLSupport.OPENCL_SYSTEM_PROPERTY, "true")

        when:
        OpenCLSupport.initializeInBackground()

        then:
        new PollingConditions(timeout: 30).eventually {
            def probe = OpenCLSupport.AVAILABILITY_PROBE.get()
            assert probe?.isDone()
            assert !probe.get() || OpenCLSupport.SHARED_CONTEXT.get() != null
        }
    }

    def "the background initialization does nothing when OpenCL is disabled"() {
        given:
        System.setProperty(OpenCLSupport.OPENCL_SYSTEM_PROPERTY, "false")

        when:
        OpenCLSupport.initializeInBackground()
        Thread.sleep(200)

        then:
        OpenCLSupport.AVAILABILITY_PROBE.get() == null
        OpenCLSupport.SHARED_CONTEXT.get() == null
    }

    def "the background initialization doesn't probe again once OpenCL was probed"() {
        given:
        System.setProperty(OpenCLSupport.OPENCL_SYSTEM_PROPERTY, "true")
        OpenCLSupport.isAvailable()
        def probe = OpenCLSupport.AVAILABILITY_PROBE.get()

        when:
        OpenCLSupport.initializeInBackground()
        Thread.sleep(200)

        then:
        OpenCLSupport.AVAILABILITY_PROBE.get().is(probe)
    }

    def "threads which initialize OpenCL and ask for the context at the same time share a single context"() {
        given:
        System.setProperty(OpenCLSupport.OPENCL_SYSTEM_PROPERTY, "true")
        def pool = Executors.newFixedThreadPool(THREADS)
        def start = new CountDownLatch(1)

        when:
        def futures = (1..THREADS).collect {
            pool.submit({
                start.await()
                OpenCLSupport.initializeInBackground()
                OpenCLSupport.getContext()
            } as Callable<OpenCLContext>)
        }
        start.countDown()
        def contexts = futures*.get(60, TimeUnit.SECONDS)

        then:
        contexts.every { it.is(contexts.first()) }
        (contexts.first() != null) == OpenCLSupport.isAvailable()
        contexts.first().is(OpenCLSupport.SHARED_CONTEXT.get())

        cleanup:
        pool.shutdownNow()
    }
}
