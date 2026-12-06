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
package me.champeau.a4j.utilities

import spock.lang.Specification
import spock.lang.TempDir

import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

class SharedArenasTest extends Specification {
    @TempDir
    Path tempDir

    def "a mapped file is released when its arena is closed"() {
        given:
        def arena = SharedArenas.create()
        def mapped = map(arena)

        when:
        arena.close()
        mapped.get(ValueLayout.JAVA_BYTE, 0)

        then:
        thrown(IllegalStateException)
    }

    def "a mapped file stays readable after its arena is closed when the garbage collector releases it"() {
        given:
        def arena = SharedArenas.create(true)
        def mapped = map(arena)

        when:
        arena.close()

        then:
        mapped.get(ValueLayout.JAVA_BYTE, 0) == (byte) 42
    }

    private MemorySegment map(Arena arena) {
        def file = tempDir.resolve("data.raw")
        Files.write(file, [42, 43, 44, 45] as byte[])
        try (def channel = FileChannel.open(file, StandardOpenOption.READ)) {
            return channel.map(FileChannel.MapMode.READ_ONLY, 0, 4, arena)
        }
    }
}
