package com.klabis.common.mvc;

import com.klabis.common.concurrency.EntityTag;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * Sends the {@code ETag} of the data an edit form is filled with.
 * <p>
 * Use this instead of {@code ResponseEntity.eTag()}: with that Spring answers a conditional read by 304 or 412 on its
 * own, although the response carries more than the tag covers (links, permissions, related data). The header written
 * here is added after that check, so the tag serves only for {@code If-Match}.
 */
@ControllerAdvice
public class EditStateETag implements ResponseBodyAdvice<Object> {

    private static final String ATTRIBUTE = EditStateETag.class.getName();

    public static void send(EntityTag tag) {
        RequestContextHolder.currentRequestAttributes().setAttribute(ATTRIBUTE, tag, RequestAttributes.SCOPE_REQUEST);
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public @Nullable Object beforeBodyWrite(@Nullable Object body, MethodParameter returnType, MediaType contentType,
                                            Class<? extends HttpMessageConverter<?>> converterType,
                                            ServerHttpRequest request, ServerHttpResponse response) {
        var tag = (EntityTag) RequestContextHolder.currentRequestAttributes()
                .getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (tag != null) {
            response.getHeaders().setETag(tag.headerValue());
        }
        return body;
    }
}
