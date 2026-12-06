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
package me.champeau.a4j.utilities;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;

/**
 * Creates the arenas of memory which is used by several threads and must be
 * released at a known time, like mapped files.
 * <p>
 * A native image cannot close a shared arena when it supports the Vector
 * API. There, the memory is released by the garbage collector once nothing
 * uses it anymore, and closing the arena does nothing. Nothing else knows
 * about that difference: once native images can close shared arenas,
 * {@link #create()} only has to return {@link Arena#ofShared()}.
 */
public final class SharedArenas {
    private static final boolean NATIVE_IMAGE = System.getProperty("org.graalvm.nativeimage.imagecode") != null;

    private SharedArenas() {
    }

    /**
     * Creates an arena which can be used by several threads.
     *
     * @return a new arena
     */
    public static Arena create() {
        return create(NATIVE_IMAGE);
    }

    static Arena create(boolean releasedByGarbageCollector) {
        return releasedByGarbageCollector ? new GarbageCollectedArena(Arena.ofAuto()) : Arena.ofShared();
    }

    private record GarbageCollectedArena(Arena delegate) implements Arena {
        @Override
        public MemorySegment allocate(long byteSize, long byteAlignment) {
            return delegate.allocate(byteSize, byteAlignment);
        }

        @Override
        public MemorySegment.Scope scope() {
            return delegate.scope();
        }

        @Override
        public void close() {
        }
    }
}
