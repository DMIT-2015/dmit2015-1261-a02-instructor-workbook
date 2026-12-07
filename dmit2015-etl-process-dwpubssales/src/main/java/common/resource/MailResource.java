package common.resource;

import common.ejb.EmailSessionBean;

import jakarta.inject.Inject;
import jakarta.json.JsonObject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.net.URI;

@Path("mail")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class MailResource {

    @Inject
    private EmailSessionBean mailBean;

    @POST
    public Response sendMail(JsonObject mailJsonObject,
                             @Context UriInfo uriInfo) {
        try {
            mailBean.sendTextEmail(
                    mailJsonObject.getString("mailToAddresses"),
                    mailJsonObject.getString("mailSubject"),
                    mailJsonObject.getString("mailText")
            );

            URI location = uriInfo.getAbsolutePathBuilder()
                    .build();

            return Response.created(location).build();

        } catch (Exception ex) {
            return Response.serverError()
                    .entity(ex.getMessage())
                    .build();
        }
    }

    @POST
    @Path("html")
    public Response sendHtmlMail(JsonObject mailJsonObject,
                                 @Context UriInfo uriInfo) {
        try {
            mailBean.sendHtmlEmail(
                    mailJsonObject.getString("mailToAddresses"),
                    mailJsonObject.getString("mailSubject"),
                    mailJsonObject.getString("mailText")
            );

            URI location = uriInfo.getAbsolutePathBuilder()
                    .build();

            return Response.created(location).build();

        } catch (Exception ex) {
            return Response.serverError()
                    .entity(ex.getMessage())
                    .build();
        }
    }
}