package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.protocol.v1.SensorState

internal fun SensorReading?.monitoringCurrentValue(): Double? =
    this
        ?.takeIf {
            it.state == SensorState.SENSOR_STATE_OK && it.hasValue() && it.value.isFinite()
        }?.value
