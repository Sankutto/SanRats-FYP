package com.sanrats.tabepm.sdk.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanrats.tabepm.sdk.annotation.ExecutionMode;
import com.sanrats.tabepm.sdk.annotation.ExtensionPoint;
import com.sanrats.tabepm.sdk.annotation.FallbackPolicy;
import com.sanrats.tabepm.sdk.cache.BindingCache;
import com.sanrats.tabepm.sdk.client.TabepmClient;
import com.sanrats.tabepm.sdk.config.ExtensionPointSdkProperties;
import com.sanrats.tabepm.sdk.context.RequestContextHolder;
import com.sanrats.tabepm.sdk.exception.CustomizationException;
import com.sanrats.tabepm.sdk.invoker.CustomizationInvoker;
import com.sanrats.tabepm.sdk.model.BindingInfo;
import com.sanrats.tabepm.sdk.model.CustomizationResponse;
import com.sanrats.tabepm.sdk.model.SessionCustomizations;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * Unit tests for ExtensionPointAspect.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExtensionPointAspectTest {

    @Mock
    private ExtensionPointSdkProperties properties;
    @Mock
    private RequestContextHolder requestContextHolder;
    @Mock
    private BindingCache bindingCache;
    @Mock
    private TabepmClient tabepmClient;
    @Mock
    private CustomizationInvoker customizationInvoker;
    @Mock
    private ProceedingJoinPoint joinPoint;
    @Mock
    private MethodSignature methodSignature;
    @Mock
    private ExtensionPoint extensionPoint;

    private ObjectMapper objectMapper;
    private ExtensionPointAspect aspect;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        aspect = new ExtensionPointAspect(properties, requestContextHolder, bindingCache,
                tabepmClient, customizationInvoker, objectMapper);

        // Setup common mocks
        when(properties.isEnabled()).thenReturn(true);

        var loggingConfig = new ExtensionPointSdkProperties.LoggingConfig();
        loggingConfig.setLogFallbacks(true);
        when(properties.getLogging()).thenReturn(loggingConfig);
    }

    @Test
    @DisplayName("Should execute default when SDK is disabled")
    void shouldExecuteDefaultWhenSdkDisabled() throws Throwable {
        // Arrange
        when(properties.isEnabled()).thenReturn(false);
        when(extensionPoint.key()).thenReturn("test.extension");
        when(joinPoint.proceed()).thenReturn("default result");

        // Act
        Object result = aspect.handleExtensionPoint(joinPoint, extensionPoint);

        // Assert
        assertThat(result).isEqualTo("default result");
        verify(joinPoint).proceed();
        verifyNoInteractions(customizationInvoker);
    }

    @Test
    @DisplayName("Should execute default when no customization key in request")
    void shouldExecuteDefaultWhenNoCustomizationKey() throws Throwable {
        // Arrange
        when(extensionPoint.key()).thenReturn("test.extension");
        when(requestContextHolder.getCustomizationKey()).thenReturn(Optional.empty());
        when(joinPoint.proceed()).thenReturn("default result");

        // Act
        Object result = aspect.handleExtensionPoint(joinPoint, extensionPoint);

        // Assert
        assertThat(result).isEqualTo("default result");
        verify(joinPoint).proceed();
        verifyNoInteractions(customizationInvoker);
    }

    @Test
    @DisplayName("Should execute default when no binding found")
    void shouldExecuteDefaultWhenNoBinding() throws Throwable {
        // Arrange
        when(extensionPoint.key()).thenReturn("test.extension");
        when(requestContextHolder.getCustomizationKey()).thenReturn(Optional.of("techcorp-v2"));
        when(bindingCache.getBinding("techcorp-v2", "test.extension")).thenReturn(Optional.empty());
        when(bindingCache.contains("techcorp-v2")).thenReturn(true);
        when(joinPoint.proceed()).thenReturn("default result");

        // Act
        Object result = aspect.handleExtensionPoint(joinPoint, extensionPoint);

        // Assert
        assertThat(result).isEqualTo("default result");
        verify(joinPoint).proceed();
        verifyNoInteractions(customizationInvoker);
    }

    @Test
    @DisplayName("Should call customization in BEFORE mode")
    void shouldCallCustomizationInBeforeMode() throws Throwable {
        // Arrange
        String extensionPointKey = "employee.validation.rules";
        setupMocksForCustomization(extensionPointKey, ExecutionMode.BEFORE);

        BindingInfo binding = createBinding(extensionPointKey);
        when(bindingCache.getBinding("techcorp-v2", extensionPointKey))
                .thenReturn(Optional.of(binding));

        when(customizationInvoker.invoke(any(), any()))
                .thenReturn(CustomizationResponse.success("modified input"));

        when(joinPoint.getArgs()).thenReturn(new Object[] { "original input" });
        when(joinPoint.proceed(any(Object[].class))).thenReturn("final result");
        when(methodSignature.getMethod()).thenReturn(getTestMethod());
        when(joinPoint.getSignature()).thenReturn(methodSignature);

        // Act
        Object result = aspect.handleExtensionPoint(joinPoint, extensionPoint);

        // Assert
        verify(customizationInvoker).invoke(eq(binding), any());
        verify(joinPoint).proceed(any(Object[].class));
    }

    @Test
    @DisplayName("Should fallback to default on failure with USE_DEFAULT policy")
    void shouldFallbackOnFailureWithUseDefaultPolicy() throws Throwable {
        // Arrange
        String extensionPointKey = "employee.validation.rules";
        setupMocksForCustomization(extensionPointKey, ExecutionMode.BEFORE);

        BindingInfo binding = createBinding(extensionPointKey);
        when(bindingCache.getBinding("techcorp-v2", extensionPointKey))
                .thenReturn(Optional.of(binding));

        when(customizationInvoker.invoke(any(), any()))
                .thenThrow(new CustomizationException("Service unavailable",
                        extensionPointKey, "cust-1", "http://localhost:8090"));

        when(joinPoint.getArgs()).thenReturn(new Object[] { "input" });
        when(joinPoint.proceed()).thenReturn("default result");

        // Act
        Object result = aspect.handleExtensionPoint(joinPoint, extensionPoint);

        // Assert
        assertThat(result).isEqualTo("default result");
        verify(joinPoint).proceed();
    }

    @Test
    @DisplayName("Should throw exception on failure with FAIL policy")
    void shouldThrowOnFailureWithFailPolicy() throws Throwable {
        // Arrange
        String extensionPointKey = "employee.validation.rules";

        when(extensionPoint.key()).thenReturn(extensionPointKey);
        when(extensionPoint.mode()).thenReturn(ExecutionMode.BEFORE);
        when(extensionPoint.fallbackPolicy()).thenReturn(FallbackPolicy.FAIL);

        when(requestContextHolder.getCustomizationKey()).thenReturn(Optional.of("techcorp-v2"));
        when(requestContextHolder.getTenantId()).thenReturn(Optional.of("tenant_001"));
        when(requestContextHolder.getUserId()).thenReturn(Optional.empty());
        when(requestContextHolder.getUserRole()).thenReturn(Optional.empty());
        when(requestContextHolder.getCorrelationId()).thenReturn(Optional.empty());

        BindingInfo binding = createBinding(extensionPointKey);
        when(bindingCache.getBinding("techcorp-v2", extensionPointKey))
                .thenReturn(Optional.of(binding));

        when(customizationInvoker.invoke(any(), any()))
                .thenThrow(new CustomizationException("Service unavailable",
                        extensionPointKey, "cust-1", "http://localhost:8090"));

        when(joinPoint.getArgs()).thenReturn(new Object[] { "input" });

        // Act & Assert
        assertThatThrownBy(() -> aspect.handleExtensionPoint(joinPoint, extensionPoint))
                .isInstanceOf(CustomizationException.class);
    }

    // Helper methods

    private void setupMocksForCustomization(String extensionPointKey, ExecutionMode mode) {
        when(extensionPoint.key()).thenReturn(extensionPointKey);
        when(extensionPoint.mode()).thenReturn(mode);
        when(extensionPoint.fallbackPolicy()).thenReturn(FallbackPolicy.USE_DEFAULT);

        when(requestContextHolder.getCustomizationKey()).thenReturn(Optional.of("techcorp-v2"));
        when(requestContextHolder.getTenantId()).thenReturn(Optional.of("tenant_001"));
        when(requestContextHolder.getUserId()).thenReturn(Optional.empty());
        when(requestContextHolder.getUserRole()).thenReturn(Optional.empty());
        when(requestContextHolder.getCorrelationId()).thenReturn(Optional.empty());
    }

    private BindingInfo createBinding(String extensionPointKey) {
        return BindingInfo.builder()
                .extensionPointKey(extensionPointKey)
                .executionMode("BEFORE")
                .customizationId("test-customization")
                .customizationName("Test Customization")
                .customizationEndpoint("http://localhost:8090/api/v1/customize")
                .timeoutMs(5000)
                .fallbackPolicy("USE_DEFAULT")
                .healthy(true)
                .build();
    }

    private Method getTestMethod() throws NoSuchMethodException {
        return String.class.getMethod("toString");
    }
}
