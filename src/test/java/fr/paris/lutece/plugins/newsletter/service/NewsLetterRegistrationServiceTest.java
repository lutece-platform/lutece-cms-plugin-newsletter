/*
 * Copyright (c) 2002-2026, City of Paris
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
package fr.paris.lutece.plugins.newsletter.service;

import java.sql.Timestamp;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.newsletter.business.AwaitingActivationHome;
import fr.paris.lutece.plugins.newsletter.business.NewsLetter;
import fr.paris.lutece.plugins.newsletter.business.NewsLetterHome;
import fr.paris.lutece.plugins.newsletter.business.Subscriber;
import fr.paris.lutece.plugins.newsletter.business.SubscriberHome;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * The confirmation link of a subscriber does not confirm another subscriber
 */
public class NewsLetterRegistrationServiceTest extends LuteceTestCase
{
    private static final int KEY = 123456;

    @Inject
    private NewsLetterRegistrationService _service;

    @Inject
    private NewsletterService _newsletterService;

    @Test
    public void testConfirmationKeyOfAnotherSubscriber( )
    {
        Plugin plugin = PluginService.getPlugin( NewsletterPlugin.PLUGIN_NAME );
        Timestamp now = new Timestamp( System.currentTimeMillis( ) );

        NewsLetter newsletter = new NewsLetter( );
        newsletter.setName( "confirmation test" );
        newsletter.setDateLastSending( now );
        newsletter.setWorkgroup( "all" );
        newsletter.setUnsubscribe( "TRUE" );
        newsletter.setNbSections( 1 );
        NewsLetterHome.create( newsletter, plugin );

        Subscriber subscriberA = createSubscriber( "confirm-a@example.org", plugin );
        Subscriber subscriberB = createSubscriber( "confirm-b@example.org", plugin );
        NewsLetterHome.addSubscriber( newsletter.getId( ), subscriberA.getId( ), false, now, plugin );
        NewsLetterHome.addSubscriber( newsletter.getId( ), subscriberB.getId( ), false, now, plugin );
        AwaitingActivationHome.create( subscriberA.getId( ), KEY, plugin );

        try
        {
            // The link of A with the e-mail of B
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setParameter( "email", subscriberB.getEmail( ) );
            request.setParameter( "user_id", String.valueOf( subscriberA.getId( ) ) );
            request.setParameter( "key", String.valueOf( KEY ) );
            request.setParameter( "newsletter_id", String.valueOf( newsletter.getId( ) ) );

            assertThrows( SiteMessageException.class, ( ) -> _service.doConfirmSubscribe( request ) );
            assertEquals( 0, NewsLetterHome.findNbrActiveSubscribers( newsletter.getId( ), plugin ) );
            assertTrue( AwaitingActivationHome.checkKey( subscriberA.getId( ), KEY, plugin ) );
        }
        finally
        {
            AwaitingActivationHome.remove( subscriberA.getId( ), KEY, plugin );
            NewsLetterHome.removeSubscriber( newsletter.getId( ), subscriberA.getId( ), plugin );
            NewsLetterHome.removeSubscriber( newsletter.getId( ), subscriberB.getId( ), plugin );
            SubscriberHome.remove( subscriberA.getId( ), plugin );
            SubscriberHome.remove( subscriberB.getId( ), plugin );
            NewsLetterHome.remove( newsletter.getId( ), plugin );
        }
    }

    /**
     * Two subscribers with the same e-mail (the e-mail is not unique): the unsubscription link removes both registrations, otherwise the
     * person who unsubscribed keeps receiving the newsletter
     */
    @Test
    public void testUnsubscriptionRemovesEverySubscriberOfTheEmail( )
    {
        Plugin plugin = PluginService.getPlugin( NewsletterPlugin.PLUGIN_NAME );
        Timestamp now = new Timestamp( System.currentTimeMillis( ) );
        String strEmail = "unsubscribe-twice@example.org";

        NewsLetter newsletter = new NewsLetter( );
        newsletter.setName( "unsubscription test" );
        newsletter.setDateLastSending( now );
        newsletter.setWorkgroup( "all" );
        newsletter.setUnsubscribe( "TRUE" );
        newsletter.setNbSections( 1 );
        NewsLetterHome.create( newsletter, plugin );
        NewsLetter other = new NewsLetter( );
        other.setName( "unsubscription test, other newsletter" );
        other.setDateLastSending( now );
        other.setWorkgroup( "all" );
        other.setUnsubscribe( "TRUE" );
        other.setNbSections( 1 );
        NewsLetterHome.create( other, plugin );

        Subscriber first = createSubscriber( strEmail, plugin );
        Subscriber duplicate = createSubscriber( strEmail, plugin );
        Subscriber someoneElse = createSubscriber( "unsubscribe-other@example.org", plugin );
        NewsLetterHome.addSubscriber( newsletter.getId( ), first.getId( ), true, now, plugin );
        NewsLetterHome.addSubscriber( newsletter.getId( ), duplicate.getId( ), true, now, plugin );
        NewsLetterHome.addSubscriber( other.getId( ), duplicate.getId( ), true, now, plugin );
        NewsLetterHome.addSubscriber( newsletter.getId( ), someoneElse.getId( ), true, now, plugin );

        try
        {
            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.setParameter( "email", strEmail );
            request.setParameter( "newsletter_id", String.valueOf( newsletter.getId( ) ) );
            request.setParameter( "unsubscribe_key", _newsletterService.getUnsubscriptionKey( strEmail ) );

            // The success message is thrown as a SiteMessageException
            assertThrows( SiteMessageException.class, ( ) -> _service.doUnSubscribe( request ) );

            assertFalse( NewsLetterHome.findRegistration( newsletter.getId( ), first.getId( ), plugin ) );
            assertFalse( NewsLetterHome.findRegistration( newsletter.getId( ), duplicate.getId( ), plugin ) );
            // The subscriber left without newsletter is removed, the other one keeps its other newsletter
            assertNull( SubscriberHome.findByPrimaryKey( first.getId( ), plugin ) );
            assertTrue( NewsLetterHome.findRegistration( other.getId( ), duplicate.getId( ), plugin ) );
            assertTrue( NewsLetterHome.findRegistration( newsletter.getId( ), someoneElse.getId( ), plugin ) );
        }
        finally
        {
            for ( Subscriber subscriber : new Subscriber [ ] {
                    first, duplicate, someoneElse
            } )
            {
                NewsLetterHome.removeSubscriber( newsletter.getId( ), subscriber.getId( ), plugin );
                NewsLetterHome.removeSubscriber( other.getId( ), subscriber.getId( ), plugin );
                SubscriberHome.remove( subscriber.getId( ), plugin );
            }
            NewsLetterHome.remove( newsletter.getId( ), plugin );
            NewsLetterHome.remove( other.getId( ), plugin );
        }
    }

    private Subscriber createSubscriber( String strEmail, Plugin plugin )
    {
        Subscriber subscriber = new Subscriber( );
        subscriber.setEmail( strEmail );
        subscriber.setDateSubscription( new Timestamp( System.currentTimeMillis( ) ) );

        return SubscriberHome.create( subscriber, plugin );
    }
}
