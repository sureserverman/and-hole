package org.andhole.android.data.lists

import org.andhole.android.core.filter.rules.CompiledMatcher

object SnapshotCompiler {

    fun compile(domains: Collection<String>): CompiledMatcher =
        MatcherAssembler.fromSubscribedOnly(domains)
}
