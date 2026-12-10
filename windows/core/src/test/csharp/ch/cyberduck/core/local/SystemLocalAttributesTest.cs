using System;
using System.IO;
using ch.cyberduck.core;
using NUnit.Framework;
using Path = System.IO.Path;

namespace Ch.Cyberduck.Core.Local
{
    [TestFixture]
    public class SystemLocalAttributesTest
    {
        [Test]
        public void TestPermission()
        {
            var file = Path.Combine(Path.GetTempPath(), Guid.NewGuid().ToString());
            File.WriteAllBytes(file, [1, 2, 3]);
            try
            {
                var permission = new SystemLocal(file).attributes().getPermission();
                Assert.That(permission.isReadable(), Is.True);
                Assert.That(permission.isWritable(), Is.True);
                File.SetAttributes(file, FileAttributes.ReadOnly);
                Assert.That(new SystemLocal(file).attributes().getPermission().isWritable(), Is.False);
            }
            finally
            {
                File.SetAttributes(file, FileAttributes.Normal);
                File.Delete(file);
            }
        }

        [Test]
        public void TestPermissionNotFound()
        {
            // Failure reading access control returns no access instead of throwing
            var permission = new SystemLocal(Path.Combine(Path.GetTempPath(), Guid.NewGuid().ToString())).attributes().getPermission();
            Assert.That(permission.getUser(), Is.EqualTo(Permission.Action.none));
            Assert.That(permission.isReadable(), Is.False);
        }
    }
}
