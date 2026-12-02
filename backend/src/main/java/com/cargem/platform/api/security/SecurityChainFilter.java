package com.cargem.platform.api.security;

import jakarta.servlet.Filter;

/**
 * Marker for filters that a module wants installed inside the Spring Security chain.
 *
 * <p>{@code platform} owns the security chain but must not depend on any business module. A module
 * that needs to inspect authenticated requests implements this interface; platform injects every
 * implementation and installs it after authentication. Using a dedicated marker rather than plain
 * {@link Filter} keeps unrelated filters out of the security chain. Implementations must also
 * disable their servlet auto-registration so they run exactly once.
 */
public interface SecurityChainFilter extends Filter {}
