/*
It gives you the currently logged-in user whenever another part of your application needs to know who is making a request.
*/

package com.example.backend.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.example.backend.exceptions.UnauthorizedException;

// @Component tells Spring to create and manage this class so other classes can inject it.
@Component
public class CurrentUser {
    /**
     * "Require" means this method insists that a user is signed in:
     * it returns the signed-in user's principal, or throws if there is no valid one.
     */
    public AppUserPrincipal require(){
        // Authentication describes who is signed in and how they were authenticated.
        // SecurityContextHolder provides access to the security context for this request;
        // the context stores the current Authentication.
        Authentication auth  =  SecurityContextHolder.getContext().getAuthentication();

        // The principal is the identity object stored in Authentication.
        // Check that it is our AppUserPrincipal before returning it.
        if(auth==null|| !(auth.getPrincipal() instanceof AppUserPrincipal principal)){
            // UnauthorizedException signals that this operation needs a signed-in user.
            throw new UnauthorizedException("Not Authenticated");
        }
        return principal;
    }

}
