package org.pac4j.javalin;

import io.javalin.http.*;
import org.pac4j.core.context.HttpConstants;
import org.pac4j.core.context.WebContext;
import org.pac4j.core.exception.http.HttpAction;
import org.pac4j.core.exception.http.WithContentAction;
import org.pac4j.core.exception.http.WithLocationAction;
import org.pac4j.core.http.adapter.HttpActionAdapter;
import org.pac4j.core.util.CommonHelper;

/**
 * Translates pac4j HTTP actions into Javalin responses and HTTP exceptions.
 *
 * @author Maximilian Hippler
 * @since 3.0.0
 */
public class JavalinHttpActionAdapter implements HttpActionAdapter {
    /** Shared stateless adapter instance. */
    public static final JavalinHttpActionAdapter INSTANCE = new JavalinHttpActionAdapter();

    @Override
    public Void adapt(HttpAction action, WebContext webContext) {
        CommonHelper.assertNotNull("action", action);
        CommonHelper.assertNotNull("context", webContext);
        if (webContext instanceof JavalinWebContext == false) {
            throw new RuntimeException("not a JavalinWebContext, but " + webContext.getClass().getName());
        }
        JavalinWebContext context = (JavalinWebContext) webContext;

        final int code = action.getCode();
        if (code >= 400) {
            final String authenticateHeader = context.getSavedAuthenticateHeader();
            if (authenticateHeader != null && !authenticateHeader.isBlank()) {
                context.getContext().header(HttpConstants.AUTHENTICATE_HEADER, authenticateHeader);
            }
        }

        final String content = action instanceof WithContentAction ? ((WithContentAction) action).getContent() : null;
        final boolean hasContent = content != null && !content.isEmpty();

        if (code == HttpConstants.UNAUTHORIZED) {
            throw hasContent ? new UnauthorizedResponse(content) : new UnauthorizedResponse();
        } else if (code == HttpConstants.FORBIDDEN) {
            throw hasContent ? new ForbiddenResponse(content) : new ForbiddenResponse();
        } else if (code == HttpConstants.BAD_REQUEST) {
            throw hasContent ? new BadRequestResponse(content) : new BadRequestResponse();
        } else if (action instanceof WithContentAction){
            context.getContext().status(code);
            context.getContext().result(content);
            return null;
        } else if (action instanceof WithLocationAction) {
            String location = ((WithLocationAction) action).getLocation();
            context.getContext().redirect(location, HttpStatus.forStatus(code));
            return null;
        } else {
            context.getContext().status(code);
            return null;
        }
    }
}
