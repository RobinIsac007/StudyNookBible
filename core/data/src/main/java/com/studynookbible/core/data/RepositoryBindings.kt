package com.studynookbible.core.data

import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ReminderController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryBindings {
    @Binds @Singleton abstract fun bible(repository: LocalBibleRepository): BibleRepository
    @Binds @Singleton abstract fun personal(repository: RoomPersonalRepository): PersonalRepository
    @Binds @Singleton abstract fun phase(repository: RoomPhaseRepository): PhaseRepository
    @Binds @Singleton abstract fun reminder(repository: AndroidReminderController): ReminderController
}
