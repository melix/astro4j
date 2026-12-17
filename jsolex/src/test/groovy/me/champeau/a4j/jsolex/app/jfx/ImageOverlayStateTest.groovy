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
package me.champeau.a4j.jsolex.app.jfx

import spock.lang.Specification

class ImageOverlayStateTest extends Specification {
    private static Set<String> changedFields(ImageOverlayState state) {
        ImageOverlayState.recordComponents
                .findAll { it.accessor.invoke(state) != it.accessor.invoke(ImageOverlayState.DEFAULT) }
                *.name as Set
    }

    def "no annotation is active by default"() {
        expect:
        !ImageOverlayState.DEFAULT.hasActiveAnnotations()
    }

    def "an image which only shows #annotation has active annotations"() {
        expect:
        ImageOverlayState.DEFAULT."with${annotation.capitalize()}"(true).hasActiveAnnotations()

        where:
        annotation << ImageOverlayState.recordComponents*.name.findAll { it.startsWith("draw") }
    }

    def "setting #field does not change the other fields"() {
        expect:
        changedFields(ImageOverlayState.DEFAULT."with${field.capitalize()}"(value)) == [field] as Set

        where:
        field                          | value
        "activeRegionsColor"           | "0xff0000ff"
        "activeRegionsBoxes"           | true
        "activeRegionsDetails"         | true
        "activeRegionsBackgroundColor" | "0xff0000ff"
        "activeRegionsBorderColor"     | "0xff0000ff"
        "drawCoronalHoles"             | true
        "coronalHolesTextColor"        | "0xff0000ff"
        "coronalHolesBackgroundColor"  | "0xff0000ff"
        "coronalHolesColor"            | "0xff0000ff"
        "coronalHolesFill"             | false
    }

    def "coronal holes are filled unless it was turned off"() {
        expect:
        ImageOverlayState.DEFAULT.isCoronalHolesFilled()
        !ImageOverlayState.DEFAULT.withCoronalHolesFill(false).isCoronalHolesFilled()
    }
}
