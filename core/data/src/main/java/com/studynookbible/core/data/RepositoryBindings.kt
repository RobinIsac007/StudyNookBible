package com.studynookbible.core.data

import com.studynookbible.core.domain.BibleRepository
import com.studynookbible.core.domain.PersonalRepository
import com.studynookbible.core.domain.PhaseRepository
import com.studynookbible.core.domain.ReadAloud
import com.studynookbible.core.domain.ReminderController
import com.studynookbible.core.domain.plan.PlanRepository
import com.studynookbible.core.domain.AppLanguage
import com.studynookbible.core.domain.CrossReferenceRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryBindings {
    @Binds @Singleton abstract fun bible(repository: LocalBibleRepository): BibleRepository
    @Binds abstract fun crossReferences(repository: LocalBibleRepository): CrossReferenceRepository
    @Binds @Singleton abstract fun personal(repository: RoomPersonalRepository): PersonalRepository
    @Binds @Singleton abstract fun phase(repository: RoomPhaseRepository): PhaseRepository
    @Binds @Singleton abstract fun plans(repository: RoomPlanRepository): PlanRepository
    @Binds abstract fun readAloud(impl: AndroidReadAloud): ReadAloud
    @Binds abstract fun language(impl: AndroidAppLanguage): AppLanguage
    @Binds @Singleton abstract fun reminder(repository: AndroidReminderController): ReminderController
}
