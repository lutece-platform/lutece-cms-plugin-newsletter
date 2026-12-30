/*
 * Copyright (c) 2002-2025, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.newsletter.web;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.jboss.weld.proxy.WeldClientProxy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.newsletter.business.AwaitingActivationHome;
import fr.paris.lutece.plugins.newsletter.business.NewsLetter;
import fr.paris.lutece.plugins.newsletter.business.NewsLetterHome;
import fr.paris.lutece.plugins.newsletter.business.NewsLetterProperties;
import fr.paris.lutece.plugins.newsletter.business.NewsletterPropertiesHome;
import fr.paris.lutece.plugins.newsletter.business.SendingNewsLetterHome;
import fr.paris.lutece.plugins.newsletter.business.Subscriber;
import fr.paris.lutece.plugins.newsletter.business.SubscriberHome;
import fr.paris.lutece.plugins.newsletter.service.NewsLetterRegistrationService;
import fr.paris.lutece.plugins.newsletter.service.NewsletterPlugin;
import fr.paris.lutece.plugins.newsletter.service.NewsletterService;
import fr.paris.lutece.plugins.newsletter.util.NewsLetterConstants;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.rbac.RBACHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.mail.MailItem;
import fr.paris.lutece.portal.service.mail.MailService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.message.SiteMessageService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.security.SecurityTokenHandler;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.util.mvc.admin.MVCAdminJspBean;
import fr.paris.lutece.portal.util.mvc.utils.MVCUtils;
import fr.paris.lutece.portal.web.cdi.mvc.Models;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import fr.paris.lutece.test.mocks.mail.MockMailbox;
import fr.paris.lutece.util.ErrorMessage;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.sql.DAOUtil;
import jakarta.inject.Inject;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

/**
 * The url of the site written in the links of the mails: it comes from the configuration or from a listed host, and nothing is sent without it
 */
public class NewsletterSiteUrlTest extends LuteceTestCase
{
    private static final String PROPERTY_ALLOWED_HOSTS = "lutece.security.allowedHosts";
    private static final String PROPERTY_PROD_URL = "lutece.prod.url";
    private static final String [ ] PROPERTIES = {
            PROPERTY_ALLOWED_HOSTS, PROPERTY_PROD_URL
    };
    private static final String LISTED_HOST = "www.example.test";
    private static final String OTHER_HOST = "other.example.test";
    private static final String ROLE = "newsletter_site_url_test";
    private static final String KEY_URL_UNKNOWN = "newsletter.message.siteUrlUnknown";

    @Inject
    private NewsLetterRegistrationService _registrationService;
    @Inject
    private NewsletterService _newsletterService;
    @Inject
    private NewsletterJspBean _bean;
    @Inject
    private SubscriberJspBean _subscriberBean;
    @Inject
    private ISecurityTokenService _tokenService;
    @Inject
    private Models _models;

    private Plugin _plugin;
    private NewsLetter _newsletter;
    private String _strEmail;
    private boolean _bValidation;
    private boolean _bCaptcha;
    private String _strTos;
    private final List<Integer> _listRbac = new ArrayList<>( );
    private final List<String> _listMails = new ArrayList<>( );
    private final Set<MimeMessage> _setMailbox = Collections.newSetFromMap( new IdentityHashMap<>( ) );
    private int _nMailsRead;

    @BeforeEach
    public void createNewsletter( )
    {
        clearUrls( );
        _plugin = PluginService.getPlugin( NewsletterPlugin.PLUGIN_NAME );
        _strEmail = "site-url-" + System.nanoTime( ) + "@example.org";

        NewsLetterProperties properties = NewsletterPropertiesHome.find( _plugin );
        _bValidation = properties.isValidationActive( );
        _bCaptcha = properties.isCaptchaActive( );
        _strTos = properties.getTOS( );
        setValidation( true );

        _newsletter = new NewsLetter( );
        _newsletter.setName( "site url test" );
        _newsletter.setDateLastSending( new Timestamp( System.currentTimeMillis( ) ) );
        _newsletter.setWorkgroup( "all" );
        _newsletter.setUnsubscribe( "TRUE" );
        _newsletter.setNbSections( 1 );
        _newsletter.setTestRecipients( _strEmail );
        _newsletter.setTestSubject( "test" );
        NewsLetterHome.create( _newsletter, _plugin );
        _newsletter.setHtml( "<p>content</p>" );
        NewsLetterHome.update( _newsletter, _plugin );

        for ( String strType : new String [ ] {
                NewsLetter.RESOURCE_TYPE, "NEWSLETTER_SUBSCRIBER"
        } )
        {
            RBAC rbac = new RBAC( );
            rbac.setRoleKey( ROLE );
            rbac.setResourceTypeKey( strType );
            rbac.setResourceId( RBAC.WILDCARD_RESOURCES_ID );
            rbac.setPermissionKey( RBAC.WILDCARD_PERMISSIONS_KEY );
            _listRbac.add( RBACHome.create( rbac ).getRBACId( ) );
        }
    }

    @AfterEach
    public void removeNewsletter( )
    {
        clearUrls( );
        Subscriber subscriber = SubscriberHome.findByEmail( _strEmail, _plugin );

        if ( subscriber != null )
        {
            NewsLetterHome.removeSubscriber( _newsletter.getId( ), subscriber.getId( ), _plugin );
            AwaitingActivationHome.removeByUser( subscriber.getId( ), _plugin );
            SubscriberHome.remove( subscriber.getId( ), _plugin );
        }

        NewsLetterHome.remove( _newsletter.getId( ), _plugin );
        _listRbac.forEach( RBACHome::remove );

        NewsLetterProperties properties = NewsletterPropertiesHome.find( _plugin );
        properties.setValidationActive( _bValidation );
        properties.setCaptchaActive( _bCaptcha );
        properties.setTOS( _strTos );
        NewsletterPropertiesHome.update( properties, _plugin );
    }

    /**
     * Neither url nor list of hosts, or a host that is not in the list: the subscription waits for its confirmation, and no mail is sent
     */
    @Test
    public void testSubscriptionWithoutTheUrlOfTheSite( )
    {
        for ( String strAllowedHosts : new String [ ] {
                "", LISTED_HOST
        } )
        {
            System.setProperty( PROPERTY_ALLOWED_HOSTS, strAllowedHosts );
            assertEquals( "newsletter.siteMessage.subscription_ok.messageMailNotSent", subscribe( OTHER_HOST ), strAllowedHosts );
            assertNoMail( strAllowedHosts );

            Subscriber subscriber = SubscriberHome.findByEmail( _strEmail, _plugin );
            assertNotNull( subscriber, "the subscription stays open" );
            assertEquals( 0, countKeys( subscriber ), "no key without a mail" );
            assertEquals( Collections.singletonList( _newsletter.getId( ) ), pendingNewsletters( subscriber ) );
        }
    }

    /**
     * The url of the configuration, whatever the host of the request, or the one of a listed host. The form filled in again sends the mail that was
     * not sent, for the same subscriber
     */
    @Test
    public void testSubscriptionWithTheUrlOfTheSite( )
    {
        subscribe( OTHER_HOST );
        int nIdSubscriber = SubscriberHome.findByEmail( _strEmail, _plugin ).getId( );

        System.setProperty( PROPERTY_PROD_URL, "https://prod.example.test/site" );
        assertEquals( NewsLetterConstants.PROPERTY_SUBSCRIPTION_OK_ALERT_MESSAGE_CONFIRM, subscribe( OTHER_HOST ) );
        assertLink( "https://prod.example.test/site/jsp/site/Portal.jsp" );

        Subscriber subscriber = SubscriberHome.findByEmail( _strEmail, _plugin );
        assertEquals( nIdSubscriber, subscriber.getId( ), "the same subscriber" );
        assertEquals( Collections.singletonList( _newsletter.getId( ) ), pendingNewsletters( subscriber ), "one subscription" );
        assertEquals( 1, countKeys( subscriber ) );

        System.clearProperty( PROPERTY_PROD_URL );
        System.setProperty( PROPERTY_ALLOWED_HOSTS, LISTED_HOST );
        assertEquals( NewsLetterConstants.PROPERTY_SUBSCRIPTION_OK_ALERT_MESSAGE_CONFIRM, subscribe( LISTED_HOST ) );
        assertLink( "http://" + LISTED_HOST );
    }

    /**
     * Without confirmation, no mail is needed: the url of the site changes nothing
     */
    @Test
    public void testSubscriptionWithoutConfirmation( )
    {
        setValidation( false );
        assertEquals( NewsLetterConstants.PROPERTY_SUBSCRIPTION_OK_ALERT_MESSAGE, subscribe( OTHER_HOST ) );
        assertNoMail( "no mail" );
        assertEquals( 1, NewsLetterHome.findNbrActiveSubscribers( _newsletter.getId( ), _plugin ) );
    }

    /**
     * The services send nothing with an empty url
     */
    @Test
    public void testServicesWithoutUrl( )
    {
        Subscriber subscriber = createSubscriber( true );
        String [ ] ids = {
                String.valueOf( _newsletter.getId( ) )
        };

        for ( String strUrl : new String [ ] {
                null, "", " "
        } )
        {
            assertFalse( _registrationService.sendConfirmationMail( subscriber, ids, strUrl, Locale.FRENCH, Locale.FRENCH ) );
            AtomicInteger nSent = new AtomicInteger( );
            _newsletterService.sendMail( _newsletter, "object", strUrl, new HtmlTemplate( "content" ), Collections.singletonList( subscriber ), nSent );
            assertEquals( 0, nSent.get( ) );
        }

        assertEquals( 0, countKeys( subscriber ) );
        assertNoMail( "no mail" );
    }

    /**
     * The screens of the back office refuse to send, and to compose a content whose links would have no host
     *
     * @throws Exception
     *             if a page fails
     */
    @Test
    public void testBackOfficeWithoutTheUrlOfTheSite( ) throws Exception
    {
        createSubscriber( true );
        System.setProperty( PROPERTY_ALLOWED_HOSTS, LISTED_HOST );

        assertRefused( "content generated", request -> {
            request.addParameter( "generate", "true" );
            _bean.getComposeNewsLetter( request, null );
        } );
        assertRefused( "confirmation of the sending", request -> {
            request.addParameter( "newsletter_object", "object" );
            _bean.getConfirmSendNewsLetter( request, null );
        } );
        assertRefused( "confirmation of the test", request -> _bean.getConfirmTestNewsLetter( request ) );
        assertRefused( "test", request -> _bean.doTestNewsLetter( request ) );
        assertRefused( "sending", request -> {
            request.addParameter( SecurityTokenHandler.MARK_CSRF_TOKEN, _tokenService.getToken( request, "sendNewsLetter" ) );
            _bean.doSendNewsLetter( request );
        } );

        _newsletter.setHtml( "<img src=\"" + NewsLetterConstants.WEBAPP_PATH_FOR_LINKSERVICE + "image.png\">" );
        NewsLetterHome.update( _newsletter, _plugin );
        assertRefused( "content with a marker", request -> _bean.getComposeNewsLetter( request, null ) );
        assertEquals( _newsletter.getHtml( ), NewsLetterHome.findByPrimaryKey( _newsletter.getId( ), _plugin ).getHtml( ), "the content is unchanged" );

        assertNoMail( "no mail" );
        assertNull( SendingNewsLetterHome.findLastSendingForNewsletterId( _newsletter.getId( ), _plugin ), "no sending is kept" );
    }

    /**
     * With the url of the configuration, the test is sent
     *
     * @throws Exception
     *             if the page fails
     */
    @Test
    public void testTestOfANewsletterWithTheUrlOfTheSite( ) throws Exception
    {
        System.setProperty( PROPERTY_ALLOWED_HOSTS, LISTED_HOST );
        System.setProperty( PROPERTY_PROD_URL, "https://prod.example.test/site" );
        _bean.doTestNewsLetter( newsletterRequest( ) );
        assertLink( "https://prod.example.test/site/" );
    }

    /**
     * The confirmation of a subscriber is not sent again without the url of the site, and the screen does not say that nothing is pending
     *
     * @throws Exception
     *             if the page fails
     */
    @Test
    public void testResendTheConfirmationWithoutTheUrlOfTheSite( ) throws Exception
    {
        Subscriber subscriber = createSubscriber( false );
        System.setProperty( PROPERTY_ALLOWED_HOSTS, LISTED_HOST );

        MockHttpServletRequest request = adminRequest( _subscriberBean, SubscriberJspBean.RIGHT_NEWSLETTER_SUBSCRIBER_MANAGEMENT );
        request.addParameter( "operation", "resendConfirmation" );
        request.addParameter( "id_subscriber", String.valueOf( subscriber.getId( ) ) );
        _subscriberBean.doProcessSubscribers( request );

        Collection<?> errors = _models.get( MVCUtils.MARK_ERRORS, Collection.class );
        assertEquals( 1, errors.size( ) );
        assertEquals( I18nService.getLocalizedString( KEY_URL_UNKNOWN, Locale.FRENCH ), ( (ErrorMessage) errors.iterator( ).next( ) ).getMessage( ) );
        assertNoMail( "no mail" );
        assertEquals( 0, countKeys( subscriber ) );
    }

    /**
     * A page of the newsletters, given the request of an administrator
     */
    private interface Page
    {
        void open( MockHttpServletRequest request ) throws Exception;
    }

    private void assertRefused( String strName, Page page ) throws Exception
    {
        MockHttpServletRequest request = newsletterRequest( );
        page.open( request );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertTrue( message != null, strName );
        assertEquals( I18nService.getLocalizedString( KEY_URL_UNKNOWN, Locale.FRENCH ), String.valueOf( message.getText( Locale.FRENCH ) ), strName );
    }

    private MockHttpServletRequest newsletterRequest( ) throws Exception
    {
        MockHttpServletRequest request = adminRequest( _bean, NewsletterJspBean.RIGHT_NEWSLETTER_MANAGEMENT );
        request.addParameter( "newsletter_id", String.valueOf( _newsletter.getId( ) ) );

        return request;
    }

    /**
     * The request of an administrator who has the role of the test, the controller being initialised for it as processController does
     */
    private static MockHttpServletRequest adminRequest( MVCAdminJspBean bean, String strRight ) throws Exception
    {
        MockHttpServletRequest request = newRequest( OTHER_HOST );
        AdminUser user = new AdminUser( );
        user.setLocale( Locale.FRENCH );
        Map<String, RBACRole> roles = new HashMap<>( );
        roles.put( ROLE, new RBACRole( ROLE, ROLE ) );
        user.setRoles( roles );
        AdminUserUtils.registerAdminUserWithRight( request, user, strRight );
        bean.init( request, strRight );
        Field fieldResponse = MVCAdminJspBean.class.getDeclaredField( "_response" );
        fieldResponse.setAccessible( true );
        fieldResponse.set( ( bean instanceof WeldClientProxy ) ? ( (WeldClientProxy) bean ).getMetadata( ).getContextualInstance( ) : bean,
                new MockHttpServletResponse( ) );

        return request;
    }

    private static MockHttpServletRequest newRequest( String strHost )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setServerName( strHost );

        return request;
    }

    /**
     * Fills in the form of the site
     *
     * @return the key of the message shown to the person
     */
    private String subscribe( String strHost )
    {
        MockHttpServletRequest request = newRequest( strHost );
        request.addParameter( NewsLetterConstants.PARAMETER_EMAIL, _strEmail );
        request.addParameter( NewsLetterConstants.PARAMETER_NEWSLETTER_ID, String.valueOf( _newsletter.getId( ) ) );
        assertThrows( SiteMessageException.class, ( ) -> _registrationService.doSubscription( request ) );
        String strText = String.valueOf( SiteMessageService.getMessage( request ).getText( Locale.FRENCH ) );

        for ( String strKey : new String [ ] {
                NewsLetterConstants.PROPERTY_SUBSCRIPTION_OK_ALERT_MESSAGE, NewsLetterConstants.PROPERTY_SUBSCRIPTION_OK_ALERT_MESSAGE_CONFIRM,
                "newsletter.siteMessage.subscription_ok.messageMailNotSent"
        } )
        {
            if ( I18nService.getLocalizedString( strKey, Locale.FRENCH ).equals( strText ) )
            {
                return strKey;
            }
        }

        return strText;
    }

    private Subscriber createSubscriber( boolean bConfirmed )
    {
        Timestamp now = new Timestamp( System.currentTimeMillis( ) );
        Subscriber subscriber = new Subscriber( );
        subscriber.setEmail( _strEmail );
        subscriber.setDateSubscription( now );
        subscriber = SubscriberHome.create( subscriber, _plugin );
        NewsLetterHome.addSubscriber( _newsletter.getId( ), subscriber.getId( ), bConfirmed, now, _plugin );

        return subscriber;
    }

    private List<Integer> pendingNewsletters( Subscriber subscriber )
    {
        return new ArrayList<>( SubscriberHome.findPendingNewsletterIds( subscriber.getId( ), _plugin ) );
    }

    private int countKeys( Subscriber subscriber )
    {
        try ( DAOUtil daoUtil = new DAOUtil( "SELECT COUNT(*) FROM newsletter_awaiting_confirmation WHERE id_user = ?", _plugin ) )
        {
            daoUtil.setInt( 1, subscriber.getId( ) );
            daoUtil.executeQuery( );
            daoUtil.next( );

            return daoUtil.getInt( 1 );
        }
    }

    private void setValidation( boolean bActive )
    {
        NewsLetterProperties properties = NewsletterPropertiesHome.find( _plugin );
        properties.setValidationActive( bActive );
        properties.setCaptchaActive( false );
        properties.setTOS( null );
        NewsletterPropertiesHome.update( properties, _plugin );
    }

    /**
     * Waits for the mail that follows the ones already read, and checks the url of its links
     */
    private void assertLink( String strUrl )
    {
        int nRead = _nMailsRead;
        await( ).atMost( Duration.ofSeconds( 30 ) ).until( ( ) -> readMails( ).size( ) > nRead );
        _nMailsRead = _listMails.size( );
        assertEquals( nRead + 1, _nMailsRead, "one mail" );
        String strMail = _listMails.get( nRead );
        assertTrue( strMail.contains( strUrl ), strMail );
        assertFalse( strMail.contains( OTHER_HOST ), strMail );
    }

    private void assertNoMail( String strMessage )
    {
        await( ).during( Duration.ofSeconds( 1 ) ).atMost( Duration.ofSeconds( 5 ) ).until( ( ) -> readMails( ).size( ) == _nMailsRead );
        assertEquals( _nMailsRead, _listMails.size( ), strMessage );
    }

    /**
     * The mails sent to the address of the test. The mail daemon, signaled when a mail is queued, may already have sent some of them to the test
     * mailbox: both the queue and the mailbox are read
     */
    private List<String> readMails( ) throws MessagingException, IOException
    {
        while ( MailService.getQueue( ).size( ) > 0 )
        {
            MailItem item = MailService.getQueue( ).consume( );
            if ( item != null && _strEmail.equals( item.getRecipientsTo( ) ) )
            {
                _listMails.add( item.getMessage( ) );
            }
        }

        for ( MimeMessage message : MockMailbox.getMessages( ) )
        {
            if ( _strEmail.equals( ( (InternetAddress) message.getRecipients( Message.RecipientType.TO ) [0] ).getAddress( ) ) && _setMailbox.add( message ) )
            {
                _listMails.add( getText( message ) );
            }
        }

        return _listMails;
    }

    /**
     * The text of a mail, decoded
     */
    private static String getText( Part part ) throws MessagingException, IOException
    {
        Object content = part.getContent( );

        if ( content instanceof Multipart )
        {
            StringBuilder sb = new StringBuilder( );
            for ( int i = 0; i < ( (Multipart) content ).getCount( ); i++ )
            {
                sb.append( getText( ( (Multipart) content ).getBodyPart( i ) ) );
            }
            return sb.toString( );
        }

        return ( content instanceof InputStream ) ? new String( ( (InputStream) content ).readAllBytes( ), StandardCharsets.UTF_8 ) : String.valueOf( content );
    }

    private static void clearUrls( )
    {
        for ( String strProperty : PROPERTIES )
        {
            System.clearProperty( strProperty );
        }
    }
}
