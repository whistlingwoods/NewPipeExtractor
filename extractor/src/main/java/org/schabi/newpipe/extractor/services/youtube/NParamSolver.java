package org.schabi.newpipe.extractor.services.youtube;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Callback interface to solve YouTube's {@code n} throttling parameter from {@code base.js}
 * using an external JavaScript engine (such as Android WebView) when static regex extraction fails.
 */
public interface NParamSolver {
    /**
     * Solve the {@code n} parameter using the full {@code base.js} player code.
     *
     * @param playerJsCode the full JavaScript player code
     * @param nParam       the obfuscated {@code n} parameter value
     * @return the deobfuscated {@code n} parameter value, or {@code null} if solving failed
     */
    @Nullable
    String solveNParam(@Nonnull String playerJsCode, @Nonnull String nParam);
}
