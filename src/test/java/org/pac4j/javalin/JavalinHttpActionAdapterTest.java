package org.pac4j.javalin;

import io.javalin.http.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.exception.http.BadRequestAction;
import org.pac4j.core.exception.http.ForbiddenAction;
import org.pac4j.core.exception.http.FoundAction;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.OkAction;
import org.pac4j.core.exception.http.UnauthorizedAction;

import java.io.IOException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class JavalinHttpActionAdapterTest {

    private final HttpServletRequest req = mock(HttpServletRequest.class);
    private final HttpServletResponse res = mock(HttpServletResponse.class);
    private final Context ctx = mock(Context.class);
    private JavalinWebContext context;

    @BeforeEach
    public void setupMocks() {
        when(ctx.res()).thenReturn(res);
        when(ctx.req()).thenReturn(req);
        context = new JavalinWebContext(ctx);
    }

    @Test
    public void testActionNotNull() {
        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(null, null))
                .hasMessage("action cannot be null");
    }

    @Test
    public void testContextNotNull() {
        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(new OkAction(""), null))
                .hasMessage("context cannot be null");
    }

    @Test
    public void testAdapterWithContentAction() throws IOException  {

        JavalinHttpActionAdapter.INSTANCE.adapt(new OkAction("my-content"), context);

        verify(ctx).status(eq(200));
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(ctx).result(captor.capture());
        assertThat(captor.getValue()).isEqualTo("my-content");
    }

    @Test
    public void testAdapterWithLocationAction() {
        JavalinHttpActionAdapter.INSTANCE.adapt(new FoundAction("/redirect"), context);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(ctx).redirect(captor.capture(), eq(HttpStatus.FOUND));
        assertThat(captor.getValue()).isEqualTo("/redirect");
    }

    @Test
    public void testAdapterUnauthorized() {
        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(new UnauthorizedAction(), context))
                .isExactlyInstanceOf(UnauthorizedResponse.class);

        verify(ctx, never()).header(anyString(), anyString());
    }

    @Test
    public void testAdapterUnauthorizedWithAuthenticateHeader() {
        context.setResponseHeader(HttpConstants.AUTHENTICATE_HEADER, "Bearer realm=\"test\"");

        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(new UnauthorizedAction(), context))
                .isExactlyInstanceOf(UnauthorizedResponse.class);

        verify(ctx).header("WWW-Authenticate", "Bearer realm=\"test\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    public void testAdapterUnauthorizedWithBlankAuthenticateHeader(String header) {
        context.setResponseHeader(HttpConstants.AUTHENTICATE_HEADER, header);

        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(new UnauthorizedAction(), context))
                .isExactlyInstanceOf(UnauthorizedResponse.class);

        verify(ctx, never()).header(anyString(), anyString());
    }

    @Test
    public void testAdapterSuccessIgnoresAuthenticateHeader() {
        context.setResponseHeader(HttpConstants.AUTHENTICATE_HEADER, "Bearer realm=\"test\"");

        JavalinHttpActionAdapter.INSTANCE.adapt(new OkAction("my-content"), context);

        verify(ctx, never()).header(anyString(), anyString());
    }

    @Test
    public void testAdapterForbidden() {
        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(new ForbiddenAction(), context))
                .isExactlyInstanceOf(ForbiddenResponse.class);
    }

    @Test
    public void testAdapterBadRequest() {
        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(new BadRequestAction(), context))
                .isExactlyInstanceOf(BadRequestResponse.class);
    }

    @Test
    public void testAdapterErrorsWithContent() {
        UnauthorizedAction unauthorized = new UnauthorizedAction();
        unauthorized.setContent("my-content");
        ForbiddenAction forbidden = new ForbiddenAction();
        forbidden.setContent("my-content");
        BadRequestAction badRequest = new BadRequestAction();
        badRequest.setContent("my-content");

        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(unauthorized, context))
                .isExactlyInstanceOf(UnauthorizedResponse.class).hasMessage("my-content");
        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(forbidden, context))
                .isExactlyInstanceOf(ForbiddenResponse.class).hasMessage("my-content");
        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(badRequest, context))
                .isExactlyInstanceOf(BadRequestResponse.class).hasMessage("my-content");
    }

    @ParameterizedTest
    @NullAndEmptySource
    public void testAdapterErrorWithoutContentKeepsDefaultMessage(String content) {
        UnauthorizedAction action = new UnauthorizedAction();
        action.setContent(content);

        assertThatThrownBy(() -> JavalinHttpActionAdapter.INSTANCE.adapt(action, context))
                .isExactlyInstanceOf(UnauthorizedResponse.class)
                .hasMessage(new UnauthorizedResponse().getMessage());
    }

    @Test
    public void testAdapterAnyOtherStatus() {
        JavalinHttpActionAdapter.INSTANCE.adapt(new HttpAction(123) {}, context);

        verify(ctx).status(eq(123));
    }
}